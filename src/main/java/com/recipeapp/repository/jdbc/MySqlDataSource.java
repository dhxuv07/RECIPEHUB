package com.recipeapp.repository.jdbc;

import com.mysql.cj.jdbc.MysqlDataSource;

import javax.sql.DataSource;

/** Creates an unpooled MySQL data source for JDBC consumers. */
public final class MySqlDataSource {
    private MySqlDataSource() {
    }

    public static DataSource fromEnvironment() {
        String url = required("RECIPE_DB_URL");
        if (!url.startsWith("jdbc:mysql://")) {
            throw new IllegalStateException("RECIPE_DB_URL must be a MySQL JDBC URL");
        }

        MysqlDataSource source = new MysqlDataSource();
        source.setURL(url);
        source.setUser(required("RECIPE_DB_USER"));
        String password = System.getenv("RECIPE_DB_PASSWORD");
        if (password != null) {
            source.setPassword(password);
        }
        return source;
    }

    private static String required(String variable) {
        String value = System.getenv(variable);
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("Set " + variable + " before opening MySQL connections");
        }
        return value;
    }
}
