package com.recipeapp.repository.jdbc;

import com.recipeapp.exception.DatabaseException;
import com.recipeapp.model.Rating;
import com.recipeapp.repository.RatingRepository;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public final class JdbcRatingRepository extends JdbcRepository implements RatingRepository {
    private static final String SELECT = "SELECT id, recipe_id, user_id, score, created_at, updated_at FROM ratings";

    private static final String BY_PAIR = " WHERE recipe_id = ? AND user_id = ?";

    public JdbcRatingRepository(DataSource dataSource) {
        super(dataSource);
    }

    static void insert(Connection connection, Rating rating, Instant created, Instant updated) throws SQLException {
        execute(connection, """
                INSERT INTO ratings (id, recipe_id, user_id, score, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?)
                """, rating.getId(), rating.getRecipeId(), rating.getUserId(), rating.getScore(), created, updated);
    }

    @Override
    public Rating create(Rating rating) {
        validate("create rating", rating::validate);
        Instant created = timestamp(rating.getCreatedAt(), Instant.now());
        Instant updated = timestamp(rating.getUpdatedAt(), created);
        connect("create rating", connection -> {
            insert(connection, rating, created, updated);
            return null;
        });
        rating.setCreatedAt(created);
        rating.setUpdatedAt(updated);
        return rating;
    }

    @Override
    public Optional<Rating> findById(String id) {
        return find(SELECT + " WHERE id = ?", JdbcRatingRepository::map, id);
    }

    @Override
    public Optional<Rating> findByRecipeAndUser(String recipeId, String userId) {
        return find(SELECT + BY_PAIR, JdbcRatingRepository::map, recipeId, userId);
    }

    @Override
    public List<Rating> findByRecipeId(String recipeId) {
        return list(SELECT + " WHERE recipe_id = ? ORDER BY id", JdbcRatingRepository::map, recipeId);
    }

    @Override
    public List<Rating> findByUserId(String userId) {
        return list(SELECT + " WHERE user_id = ? ORDER BY id", JdbcRatingRepository::map, userId);
    }

    @Override
    public Rating update(Rating rating) {
        validate("update rating", rating::validate);
        Instant updated = timestamp(null, Instant.now());
        // The service derives IDs, but an imported rating may have a different ID for the same pair.
        Rating stored = transaction("update rating", connection -> {
            Rating existing = one(connection, SELECT + BY_PAIR + " FOR UPDATE", JdbcRatingRepository::map,
                    rating.getRecipeId(), rating.getUserId())
                    .orElseThrow(() -> new DatabaseException("Rating not found for the recipe and user"));
            execute(connection, """
                    UPDATE ratings SET score = ?, updated_at = ?
                    WHERE recipe_id = ? AND user_id = ?
                    """, rating.getScore(), updated, rating.getRecipeId(), rating.getUserId());
            return existing;
        });
        rating.setId(stored.getId());
        rating.setCreatedAt(stored.getCreatedAt());
        rating.setUpdatedAt(updated);
        return rating;
    }

    @Override
    public void delete(String id) {
        delete("DELETE FROM ratings WHERE id = ?", id);
    }

    @Override
    public double calculateAverageRating(String recipeId) {
        return find("SELECT coalesce(avg(score), 0) FROM ratings WHERE recipe_id = ?",
                row -> row.getDouble(1), recipeId).orElseThrow();
    }

    @Override
    public long countByRecipeId(String recipeId) {
        return queryCount("SELECT count(*) FROM ratings WHERE recipe_id = ?", recipeId);
    }

    @Override
    public long count() {
        return queryCount("SELECT count(*) FROM ratings");
    }

    private static Rating map(ResultSet row) throws SQLException {
        return new Rating(row.getString("id"), row.getString("recipe_id"), row.getString("user_id"),
                row.getInt("score"), instant(row, "created_at"), instant(row, "updated_at"));
    }
}
