package com.recipeapp.migration;

/** An operator-facing migration diagnostic that omits data and credentials. */
public final class LegacyMigrationException extends RuntimeException {
    public LegacyMigrationException(String message) {
        super(message);
    }

    public LegacyMigrationException(String message, Throwable cause) {
        super(message, cause);
    }
}
