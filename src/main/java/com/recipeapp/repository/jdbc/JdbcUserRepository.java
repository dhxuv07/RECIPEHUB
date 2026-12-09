package com.recipeapp.repository.jdbc;

import com.recipeapp.exception.DatabaseException;
import com.recipeapp.model.Role;
import com.recipeapp.model.User;
import com.recipeapp.repository.UserRepository;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public final class JdbcUserRepository extends JdbcRepository implements UserRepository {
    private static final String SELECT = "SELECT id, name, email, role, active, created_at, updated_at FROM users";

    public JdbcUserRepository(DataSource dataSource) {
        super(dataSource);
    }

    @Override
    public User create(User user) {
        validate("create user", user::validate);
        Instant created = timestamp(user.getCreatedAt(), Instant.now());
        Instant updated = timestamp(user.getUpdatedAt(), created);
        connect("create user", connection -> {
            insert(connection, user, created, updated);
            return null;
        });
        user.setCreatedAt(created);
        user.setUpdatedAt(updated);
        return user;
    }

    @Override
    public Optional<User> findById(String id) {
        return find(SELECT + " WHERE id = ?", JdbcUserRepository::map, id);
    }

    @Override
    public Optional<User> findByEmail(String email) {
        return find(SELECT + " WHERE email = ?", JdbcUserRepository::map, email);
    }

    @Override
    public List<User> findAll() {
        return list(SELECT + " ORDER BY id", JdbcUserRepository::map);
    }

    @Override
    public User update(User user) {
        validate("update user", user::validate);
        Instant updated = timestamp(null, Instant.now());
        Instant created = transaction("update user", connection -> {
            Instant originalCreation = one(connection, "SELECT created_at FROM users WHERE id = ? FOR UPDATE",
                    row -> instant(row, "created_at"), user.getId())
                    .orElseThrow(() -> new DatabaseException("User not found: " + user.getId()));
            execute(connection, """
                    UPDATE users SET name = ?, email = ?, role = ?, active = ?, updated_at = ?
                    WHERE id = ?
                    """, user.getName(), user.getEmail(), user.getRole().getValue(), user.isActive(),
                    updated, user.getId());
            return originalCreation;
        });
        user.setCreatedAt(created);
        user.setUpdatedAt(updated);
        return user;
    }

    @Override
    public void delete(String id) {
        delete("DELETE FROM users WHERE id = ?", id);
    }

    @Override
    public boolean existsByEmail(String email) {
        return find("SELECT 1 FROM users WHERE email = ?", row -> row.getInt(1), email).isPresent();
    }

    @Override
    public long count() {
        return queryCount("SELECT count(*) FROM users");
    }

    static void insert(Connection connection, User user, Instant created, Instant updated) throws SQLException {
        execute(connection, """
                INSERT INTO users (id, name, email, role, active, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?)
                """, user.getId(), user.getName(), user.getEmail(), user.getRole().getValue(),
                user.isActive(), created, updated);
    }

    public Optional<User> changeName(String id, String name) {
        return changeAccountField(id, "name", name, true);
    }

    public Optional<User> changeRole(String id, Role role) {
        return changeAccountField(id, "role", role.getValue(), false);
    }

    public Optional<User> changeActive(String id, boolean active) {
        return changeAccountField(id, "active", active, false);
    }

    private Optional<User> changeAccountField(String id, String column, Object value, boolean activeOnly) {
        return transaction("update account", connection -> {
            Optional<User> existing = one(connection, SELECT + " WHERE id = ? FOR UPDATE", JdbcUserRepository::map, id);
            if (existing.isEmpty() || (activeOnly && !existing.get().isActive())) {
                return Optional.empty();
            }
            execute(connection, "UPDATE users SET " + column + " = ?, updated_at = ? WHERE id = ?",
                    value, timestamp(null, Instant.now()), id);
            return one(connection, SELECT + " WHERE id = ?", JdbcUserRepository::map, id);
        });
    }

    static User map(ResultSet row) throws SQLException {
        return new User(row.getString("id"), row.getString("name"), row.getString("email"),
                Role.fromValue(row.getString("role")), row.getBoolean("active"),
                instant(row, "created_at"), instant(row, "updated_at"));
    }
}
