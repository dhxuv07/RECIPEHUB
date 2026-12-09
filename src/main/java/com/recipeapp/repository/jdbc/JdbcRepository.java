package com.recipeapp.repository.jdbc;

import com.recipeapp.exception.DatabaseException;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

abstract class JdbcRepository {
    private final DataSource dataSource;

    JdbcRepository(DataSource dataSource) {
        this.dataSource = Objects.requireNonNull(dataSource, "dataSource");
    }

    @FunctionalInterface
    interface SqlWork<T> {
        T run(Connection connection) throws SQLException;
    }

    @FunctionalInterface
    interface RowMapper<T> {
        T map(ResultSet row) throws SQLException;
    }

    final <T> T connect(String operation, SqlWork<T> work) {
        try (Connection connection = dataSource.getConnection()) {
            return work.run(connection);
        } catch (SQLException | IllegalArgumentException failure) {
            throw new DatabaseException("Failed to " + operation, failure);
        }
    }

    final <T> T transaction(String operation, SqlWork<T> work) {
        return transaction(operation, true, work);
    }

    final <T> T transaction(String operation, boolean commitOnSuccess, SqlWork<T> work) {
        return connect(operation, connection -> {
            connection.setAutoCommit(false);
            try {
                T result = work.run(connection);
                if (commitOnSuccess) {
                    connection.commit();
                } else {
                    connection.rollback();
                }
                return result;
            } catch (SQLException | RuntimeException failure) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackFailure) {
                    failure.addSuppressed(rollbackFailure);
                }
                throw failure;
            }
        });
    }

    final <T> Optional<T> find(String sql, RowMapper<T> mapper, Object... values) {
        return connect("query " + getClass().getSimpleName(), connection -> one(connection, sql, mapper, values));
    }

    final <T> List<T> list(String sql, RowMapper<T> mapper, Object... values) {
        return connect("query " + getClass().getSimpleName(), connection -> {
            try (PreparedStatement statement = connection.prepareStatement(sql)) {
                bind(statement, values);
                try (ResultSet rows = statement.executeQuery()) {
                    List<T> result = new ArrayList<>();
                    while (rows.next()) {
                        result.add(mapper.map(rows));
                    }
                    return result;
                }
            }
        });
    }

    final long queryCount(String sql, Object... values) {
        return find(sql, row -> row.getLong(1), values).orElseThrow();
    }

    final void delete(String sql, String id) {
        connect("delete from " + getClass().getSimpleName(), connection -> execute(connection, sql, id));
    }

    static <T> Optional<T> one(Connection connection, String sql, RowMapper<T> mapper, Object... values)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            bind(statement, values);
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next() ? Optional.of(mapper.map(rows)) : Optional.empty();
            }
        }
    }

    static int execute(Connection connection, String sql, Object... values) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            bind(statement, values);
            return statement.executeUpdate();
        }
    }

    static void bind(PreparedStatement statement, Object... values) throws SQLException {
        for (int i = 0; i < values.length; i++) {
            Object value = values[i];
            statement.setObject(i + 1, value instanceof Instant instant ? LocalDateTime.ofInstant(instant, ZoneOffset.UTC) : value);
        }
    }

    static Instant instant(ResultSet row, String column) throws SQLException {
        return row.getObject(column, LocalDateTime.class).toInstant(ZoneOffset.UTC);
    }

    static Instant timestamp(Instant value, Instant fallback) {
        return Objects.requireNonNullElse(value, fallback).truncatedTo(ChronoUnit.MICROS);
    }

    static void validate(String operation, Runnable validation) {
        try {
            validation.run();
        } catch (IllegalArgumentException failure) {
            throw new DatabaseException("Failed to " + operation + ": " + failure.getMessage(), failure);
        }
    }
}
