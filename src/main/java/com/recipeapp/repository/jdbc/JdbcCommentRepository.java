package com.recipeapp.repository.jdbc;

import com.recipeapp.exception.DatabaseException;
import com.recipeapp.model.Comment;
import com.recipeapp.repository.CommentRepository;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public final class JdbcCommentRepository extends JdbcRepository implements CommentRepository {
    private static final String SELECT = "SELECT id, recipe_id, user_id, content, created_at, updated_at FROM comments";

    public JdbcCommentRepository(DataSource dataSource) {
        super(dataSource);
    }

    static void insert(Connection connection, Comment comment, Instant created, Instant updated) throws SQLException {
        execute(connection, """
                INSERT INTO comments (id, recipe_id, user_id, content, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?)
                """, comment.getId(), comment.getRecipeId(), comment.getUserId(), comment.getContent(),
                created, updated);
    }

    @Override
    public Comment create(Comment comment) {
        validate("create comment", comment::validate);
        Instant created = timestamp(comment.getCreatedAt(), Instant.now());
        Instant updated = timestamp(comment.getUpdatedAt(), created);
        connect("create comment", connection -> {
            insert(connection, comment, created, updated);
            return null;
        });
        comment.setCreatedAt(created);
        comment.setUpdatedAt(updated);
        return comment;
    }

    @Override
    public Optional<Comment> findById(String id) {
        return find(SELECT + " WHERE id = ?", JdbcCommentRepository::map, id);
    }

    @Override
    public List<Comment> findByRecipeId(String recipeId) {
        return list(SELECT + " WHERE recipe_id = ? ORDER BY id", JdbcCommentRepository::map, recipeId);
    }

    @Override
    public List<Comment> findByUserId(String userId) {
        return list(SELECT + " WHERE user_id = ? ORDER BY id", JdbcCommentRepository::map, userId);
    }

    @Override
    public Comment update(Comment comment) {
        validate("update comment", comment::validate);
        Instant updated = timestamp(null, Instant.now());
        Instant created = transaction("update comment", connection -> {
            Instant originalCreation = one(connection, "SELECT created_at FROM comments WHERE id = ? FOR UPDATE",
                    row -> instant(row, "created_at"), comment.getId())
                    .orElseThrow(() -> new DatabaseException("Comment not found: " + comment.getId()));
            execute(connection, """
                    UPDATE comments SET recipe_id = ?, user_id = ?, content = ?, updated_at = ?
                    WHERE id = ?
                    """, comment.getRecipeId(), comment.getUserId(), comment.getContent(), updated, comment.getId());
            return originalCreation;
        });
        comment.setCreatedAt(created);
        comment.setUpdatedAt(updated);
        return comment;
    }

    @Override
    public void delete(String id) {
        delete("DELETE FROM comments WHERE id = ?", id);
    }

    @Override
    public long countByRecipeId(String recipeId) {
        return queryCount("SELECT count(*) FROM comments WHERE recipe_id = ?", recipeId);
    }

    @Override
    public long count() {
        return queryCount("SELECT count(*) FROM comments");
    }

    private static Comment map(ResultSet row) throws SQLException {
        return new Comment(row.getString("id"), row.getString("recipe_id"), row.getString("user_id"),
                row.getString("content"), instant(row, "created_at"), instant(row, "updated_at"));
    }
}
