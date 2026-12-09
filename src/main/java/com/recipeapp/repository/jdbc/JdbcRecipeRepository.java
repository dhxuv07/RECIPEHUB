package com.recipeapp.repository.jdbc;

import com.recipeapp.exception.DatabaseException;
import com.recipeapp.exception.RecipeConflictException;
import com.recipeapp.exception.RecipeNotFoundException;
import com.recipeapp.model.Recipe;
import com.recipeapp.model.RecipeStatus;
import com.recipeapp.repository.RecipeRepository;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class JdbcRecipeRepository extends JdbcRepository implements RecipeRepository {
    private static final String SELECT = """
            SELECT r.id, r.author_id, r.title, r.description, r.category, r.image_url,
                   r.status, r.created_at, r.updated_at, child.kind, child.content
            FROM recipes r
            LEFT JOIN LATERAL (
                SELECT 0 AS kind, i.position, i.content
                FROM recipe_ingredients i WHERE i.recipe_id = r.id
                UNION ALL
                SELECT 1, s.position, s.content
                FROM recipe_instructions s WHERE s.recipe_id = r.id
            ) AS child ON TRUE
            """;

    private static final String INSERT_INGREDIENT =
            "INSERT INTO recipe_ingredients (recipe_id, position, content) VALUES (?, ?, ?)";
    private static final String INSERT_INSTRUCTION =
            "INSERT INTO recipe_instructions (recipe_id, position, content) VALUES (?, ?, ?)";

    public JdbcRecipeRepository(DataSource dataSource) {
        super(dataSource);
    }

    @Override
    public Recipe create(Recipe recipe) {
        validate("create recipe", recipe::validate);
        Instant created = timestamp(recipe.getCreatedAt(), Instant.now());
        Instant updated = timestamp(recipe.getUpdatedAt(), created);
        transaction("create recipe", connection -> {
            insert(connection, recipe, created, updated);
            return null;
        });
        recipe.setCreatedAt(created);
        recipe.setUpdatedAt(updated);
        return recipe;
    }

    static void insert(Connection connection, Recipe recipe, Instant created, Instant updated) throws SQLException {
        execute(connection, """
                INSERT INTO recipes (id, author_id, title, description, category, image_url,
                                     status, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                """, recipe.getId(), recipe.getAuthorId(), recipe.getTitle(), recipe.getDescription(),
                recipe.getCategory(), recipe.getImageUrl(), recipe.getStatus().getValue(), created, updated);
        writeChildren(connection, recipe);
    }

    @Override
    public Optional<Recipe> findById(String id) {
        return recipes("WHERE r.id = ?", id).stream().findFirst();
    }

    @Override
    public List<Recipe> findByAuthorId(String authorId) {
        return recipes("WHERE r.author_id = ?", authorId);
    }

    @Override
    public List<Recipe> findAll() {
        return recipes("");
    }

    @Override
    public List<Recipe> findApproved() {
        return findByStatus(RecipeStatus.APPROVED);
    }

    @Override
    public List<Recipe> findPending() {
        return findByStatus(RecipeStatus.PENDING);
    }

    @Override
    public List<Recipe> findByStatus(RecipeStatus status) {
        return recipes("WHERE r.status = ?", status.getValue());
    }

    @Override
    public List<Recipe> searchByTitle(String keyword) {
        return recipes("WHERE locate(lower(?), lower(r.title)) > 0", keyword);
    }

    @Override
    public List<Recipe> findByCategory(String category) {
        return recipes("WHERE r.category = ?", category);
    }

    @Override
    public Recipe update(Recipe recipe) {
        return writeUpdate(recipe, null);
    }

    @Override
    public Recipe updateIfUnchanged(Recipe recipe, Instant expectedUpdatedAt) {
        return writeUpdate(recipe, Objects.requireNonNull(expectedUpdatedAt));
    }

    private Recipe writeUpdate(Recipe recipe, Instant expectedUpdatedAt) {
        validate("update recipe", recipe::validate);
        var timestamps = transaction("update recipe", connection -> {
            var previous = one(connection, "SELECT created_at, updated_at FROM recipes WHERE id = ? FOR UPDATE",
                    row -> new RecipeTimestamps(instant(row, "created_at"), instant(row, "updated_at")), recipe.getId())
                    .orElseThrow(() -> expectedUpdatedAt == null
                            ? new DatabaseException("Recipe not found: " + recipe.getId())
                            : new RecipeNotFoundException("Recipe not found: " + recipe.getId()));
            if (expectedUpdatedAt != null && !expectedUpdatedAt.equals(previous.updated())) {
                throw new RecipeConflictException();
            }
            Instant updated = timestamp(null, Instant.now());
            if (!updated.isAfter(previous.updated())) {
                updated = previous.updated().plusNanos(1_000);
            }
            execute(connection, """
                    UPDATE recipes
                    SET author_id = ?, title = ?, description = ?, category = ?, image_url = ?,
                        status = ?, updated_at = ?
                    WHERE id = ?
                    """, recipe.getAuthorId(), recipe.getTitle(), recipe.getDescription(), recipe.getCategory(),
                    recipe.getImageUrl(), recipe.getStatus().getValue(), updated, recipe.getId());
            execute(connection, "DELETE FROM recipe_ingredients WHERE recipe_id = ?", recipe.getId());
            execute(connection, "DELETE FROM recipe_instructions WHERE recipe_id = ?", recipe.getId());
            writeChildren(connection, recipe);
            return new RecipeTimestamps(previous.created(), updated);
        });
        recipe.setCreatedAt(timestamps.created());
        recipe.setUpdatedAt(timestamps.updated());
        return recipe;
    }

    @Override
    public void delete(String id) {
        delete("DELETE FROM recipes WHERE id = ?", id);
    }

    @Override
    public long countByStatus(RecipeStatus status) {
        return queryCount("SELECT count(*) FROM recipes WHERE status = ?", status.getValue());
    }

    @Override
    public long count() {
        return queryCount("SELECT count(*) FROM recipes");
    }

    private record RecipeTimestamps(Instant created, Instant updated) {
    }

    private List<Recipe> recipes(String where, Object... values) {
        String sql = SELECT + where + " ORDER BY r.id, child.kind, child.position";
        return connect("query recipes", connection -> {
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                bind(statement, values);
                try (ResultSet rows = statement.executeQuery()) {
                    return mapRecipes(rows);
                }
            }
        });
    }

    private static void writeChildren(Connection connection, Recipe recipe) throws SQLException {
        writeChildren(connection, INSERT_INGREDIENT, recipe.getId(), recipe.getIngredients());
        writeChildren(connection, INSERT_INSTRUCTION, recipe.getId(), recipe.getInstructions());
    }

    private static void writeChildren(Connection connection, String sql, String recipeId, List<String> entries)
            throws SQLException {
        if (entries == null || entries.isEmpty()) {
            return;
        }
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, recipeId);
            int position = 0;
            for (String content : entries) {
                statement.setInt(2, position++);
                statement.setString(3, content);
                statement.addBatch();
            }
            statement.executeBatch();
        }
    }

    private static List<Recipe> mapRecipes(ResultSet rows) throws SQLException {
        List<Recipe> recipes = new ArrayList<>();
        Recipe current = null;
        while (rows.next()) {
            String id = rows.getString("id");
            if (current == null || !current.getId().equals(id)) {
                current = new Recipe(id, rows.getString("author_id"), rows.getString("title"),
                        rows.getString("description"), rows.getString("category"), new ArrayList<>(),
                        new ArrayList<>(), rows.getString("image_url"), RecipeStatus.fromValue(rows.getString("status")),
                        instant(rows, "created_at"), instant(rows, "updated_at"));
                recipes.add(current);
            }
            String content = rows.getString("content");
            if (content != null) {
                List<String> lines = rows.getInt("kind") == 0 ? current.getIngredients() : current.getInstructions();
                lines.add(content);
            }
        }
        return recipes;
    }
}
