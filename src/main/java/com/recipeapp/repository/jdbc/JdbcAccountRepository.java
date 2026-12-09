package com.recipeapp.repository.jdbc;

import com.recipeapp.exception.DatabaseException;
import com.recipeapp.model.Role;
import com.recipeapp.model.User;

import javax.sql.DataSource;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Optional;

public final class JdbcAccountRepository extends JdbcRepository {
    public record Credential(byte[] salt, byte[] passwordHash, int iterations) {
    }

    public record SignInAccount(User user, Credential credential) {
    }

    public JdbcAccountRepository(DataSource source) {
        super(source);
    }

    public User create(User user, Credential credential) {
        validate("create account", user::validate);
        Instant now = timestamp(null, Instant.now());
        transaction("create account", connection -> {
            JdbcUserRepository.insert(connection, user, now, now);
            execute(connection, """
                    INSERT INTO user_credentials (user_id, salt, password_hash, iterations)
                    VALUES (?, ?, ?, ?)
                    """, user.getId(), credential.salt(), credential.passwordHash(), credential.iterations());
            return null;
        });
        user.setCreatedAt(now);
        user.setUpdatedAt(now);
        return user;
    }

    public boolean provisionLegacyCredential(String id, Credential credential) {
        try {
            return connect("provision a local credential", connection -> execute(connection, """
                    INSERT INTO user_credentials (user_id, salt, password_hash, iterations)
                    SELECT id, ?, ?, ? FROM users
                    WHERE id = ? AND active = TRUE
                    """, credential.salt(), credential.passwordHash(), credential.iterations(), id)) == 1;
        } catch (DatabaseException failure) {
            if (failure.getCause() instanceof SQLException sql && sql.getErrorCode() == 1062) {
                return false;
            }
            throw failure;
        }
    }

    public Optional<SignInAccount> findForSignIn(String email) {
        return find("""
                SELECT u.id, u.name, u.email, u.role, u.active, u.created_at, u.updated_at,
                       c.salt, c.password_hash, c.iterations
                FROM users u JOIN user_credentials c ON c.user_id = u.id
                WHERE u.email = ?
                """, row -> new SignInAccount(JdbcUserRepository.map(row),
                new Credential(row.getBytes("salt"), row.getBytes("password_hash"), row.getInt("iterations"))), email);
    }

    public boolean promoteRegisteredAccount(String email) {
        return connect("provision administrator", connection -> execute(connection, """
                UPDATE users u JOIN user_credentials c ON c.user_id = u.id
                SET u.role = ?, u.updated_at = ?
                WHERE u.email = ? AND u.active = TRUE
                """, Role.ADMIN.getValue(), timestamp(null, Instant.now()), email)) == 1;
    }

    public boolean replaceAdminCredential(String email, Credential credential) {
        return connect("reset administrator password", connection -> execute(connection, """
                UPDATE user_credentials c JOIN users u ON u.id = c.user_id
                SET c.salt = ?, c.password_hash = ?, c.iterations = ?
                WHERE u.email = ? AND u.active = TRUE AND u.role = ?
                """, credential.salt(), credential.passwordHash(), credential.iterations(),
                email, Role.ADMIN.getValue())) == 1;
    }
}
