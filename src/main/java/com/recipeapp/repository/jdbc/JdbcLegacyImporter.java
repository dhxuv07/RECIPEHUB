package com.recipeapp.repository.jdbc;

import com.recipeapp.auth.PasswordAccounts;
import com.recipeapp.migration.LegacyMigrationException;
import com.recipeapp.migration.LegacySnapshot;
import com.recipeapp.model.User;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

/** Loads a snapshot into a dedicated, migrated, empty MySQL database. */
public final class JdbcLegacyImporter extends JdbcRepository {
    private static final List<String> TABLES = List.of("users", "user_credentials", "recipes", "recipe_ingredients",
            "recipe_instructions", "comments", "ratings", "activity_logs", "settings");

    public JdbcLegacyImporter(DataSource source) {
        super(source);
    }

    public void importSnapshot(LegacySnapshot snapshot, String expectedDatabase, boolean apply) {
        transaction("import legacy snapshot", apply, connection -> {
            // The empty table reads hold locks through commit or rollback.
            connection.setTransactionIsolation(Connection.TRANSACTION_SERIALIZABLE);
            requireEmptyTarget(connection, expectedDatabase);

            insertRows("users", snapshot.users(), row -> {
                row.validate();
                User user = new User(row.getId(), row.getName(), PasswordAccounts.normalizeEmail(row.getEmail()),
                        row.getRole(), row.isActive(), row.getCreatedAt(), row.getUpdatedAt());
                JdbcUserRepository.insert(connection, user, time(row.getCreatedAt()), time(row.getUpdatedAt()));
            });
            insertRows("recipes", snapshot.recipes(), row -> {
                row.validate();
                JdbcRecipeRepository.insert(connection, row, time(row.getCreatedAt()), time(row.getUpdatedAt()));
            });
            insertRows("comments", snapshot.comments(), row -> {
                row.validate();
                JdbcCommentRepository.insert(connection, row, time(row.getCreatedAt()), time(row.getUpdatedAt()));
            });
            insertRows("ratings", snapshot.ratings(), row -> {
                row.validate();
                JdbcRatingRepository.insert(connection, row, time(row.getCreatedAt()), time(row.getUpdatedAt()));
            });
            insertRows("activityLogs", snapshot.activityLogs(), row -> {
                row.validate();
                JdbcActivityLogRepository.insert(connection, row, time(row.getTimestamp()));
            });
            insertRows("settings", snapshot.settings(), row -> {
                row.validate();
                JdbcSettingsRepository.insert(connection, row, time(row.getUpdatedAt()));
            });
            return null;
        });
    }

    private static void requireEmptyTarget(Connection connection, String expectedDatabase) throws SQLException {
        if (expectedDatabase == null || expectedDatabase.isBlank()
                || !expectedDatabase.equals(connection.getCatalog())) {
            throw new LegacyMigrationException("The connected MySQL database differs from the requested target");
        }

        boolean checksEnabled = one(connection, """
                SELECT @@SESSION.foreign_key_checks = 1 AND @@SESSION.unique_checks = 1
                   AND (FIND_IN_SET('STRICT_TRANS_TABLES', @@SESSION.sql_mode) > 0
                        OR FIND_IN_SET('STRICT_ALL_TABLES', @@SESSION.sql_mode) > 0)
                """, row -> row.getBoolean(1)).orElse(false);
        if (!checksEnabled) {
            throw new LegacyMigrationException("Enable strict SQL mode, foreign keys, and unique checks for the import");
        }

        for (String table : TABLES) {
            boolean transactional = one(connection, """
                    SELECT 1 FROM information_schema.tables
                    WHERE table_schema = ? AND table_name = ? AND engine = 'InnoDB'
                    """, row -> row.getInt(1), expectedDatabase, table).isPresent();
            if (!transactional) {
                throw new LegacyMigrationException("Apply V001 and V002 to the target. Expected an InnoDB table named "
                        + table);
            }
            if (one(connection, "SELECT 1 FROM " + table + " LIMIT 1", row -> row.getInt(1)).isPresent()) {
                throw new LegacyMigrationException("The target database must be empty. Table " + table + " contains rows");
            }
        }
    }

    private static Instant time(Instant value) {
        if (value == null) {
            throw new LegacyMigrationException("A required timestamp is missing");
        }
        return value.truncatedTo(ChronoUnit.MICROS);
    }

    @FunctionalInterface
    private interface Insert<T> {
        void row(T record) throws SQLException;
    }

    private static <T> void insertRows(String collection, List<T> rows, Insert<T> insert) {
        int position = 0;
        for (T row : rows) {
            position++;
            try {
                insert.row(row);
            } catch (LegacyMigrationException problem) {
                throw new LegacyMigrationException(collection + " entry " + position + ": " + problem.getMessage(),
                        problem);
            } catch (IllegalArgumentException invalid) {
                throw new LegacyMigrationException(collection + " entry " + position + " fails model validation", invalid);
            } catch (SQLException failure) {
                String reason = switch (failure.getErrorCode()) {
                    case 1062 -> "Conflicting ID, email, rating pair, or setting key";
                    case 1452 -> "A referenced user or recipe is missing";
                    case 1048, 1264, 1292, 1406, 3819 -> "A value violates the target schema";
                    default -> "MySQL error " + failure.getErrorCode();
                };
                throw new LegacyMigrationException(collection + " entry " + position + ": " + reason, failure);
            }
        }
    }
}
