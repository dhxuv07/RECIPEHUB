package com.recipeapp.migration;

import com.google.gson.JsonParseException;
import com.recipeapp.exception.DatabaseException;
import com.recipeapp.repository.jdbc.JdbcLegacyImporter;
import com.recipeapp.repository.jdbc.MySqlDataSource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;

/** Standalone operator command. Tomcat never invokes this migration. */
public final class LegacyDataMigration {
    private LegacyDataMigration() {
    }

    public static void main(String[] args) {
        int code = run(args);
        if (code != 0) {
            System.exit(code);
        }
    }

    private static int run(String[] args) {
        try {
            if (args.length == 3 && "export".equals(args[0])) {
                export(args[1], Path.of(args[2]));
            } else if (args.length == 4 && ("check".equals(args[0]) || "apply".equals(args[0]))) {
                boolean apply = "apply".equals(args[0]);
                LegacySnapshot snapshot;
                try (var file = Files.newBufferedReader(Path.of(args[2]))) {
                    snapshot = LegacySnapshot.read(file);
                }
                if (!args[1].equals(snapshot.projectId())) {
                    throw new LegacyMigrationException("The snapshot project does not match the requested source project");
                }
                new JdbcLegacyImporter(MySqlDataSource.fromEnvironment()).importSnapshot(snapshot, args[3], apply);
                System.out.println((apply ? "Import committed. " : "Dry run rolled back. ") + snapshot.counts());
            } else {
                System.err.println("Usage: LegacyDataMigration export <project> <new-snapshot-file>");
                System.err.println("       LegacyDataMigration check|apply <project> <snapshot-file> <mysql-database>");
                return 2;
            }
            return 0;
        } catch (LegacyMigrationException failure) {
            System.err.println(failure.getMessage());
        } catch (JsonParseException failure) {
            System.err.println("The snapshot could not be read as version 1 JSON");
        } catch (IOException failure) {
            System.err.println("Could not read or create the snapshot file");
        } catch (DatabaseException failure) {
            String code = failure.getCause() instanceof SQLException sql ? " (MySQL error " + sql.getErrorCode() + ")" : "";
            System.err.println("Could not complete the import transaction" + code + ". Check the MySQL configuration.");
        } catch (InterruptedException failure) {
            Thread.currentThread().interrupt();
            System.err.println("The Firestore export was interrupted");
        } catch (Exception failure) {
            System.err.println("Migration could not start. Check the arguments and configured credentials.");
        }
        return 1;
    }

    private static void export(String expectedProject, Path destination) throws Exception {
        Path output = destination.toAbsolutePath();
        if (Files.exists(output)) {
            throw new LegacyMigrationException("Choose a new file for the snapshot");
        }
        LegacySnapshot snapshot = FirestoreSnapshotExporter.read(expectedProject);
        Path temporary = Files.createTempFile(output.getParent(), ".recipe-snapshot-", ".tmp");
        try {
            try (var file = Files.newBufferedWriter(temporary)) {
                snapshot.write(file);
            }
            Files.move(temporary, output);
        } finally {
            Files.deleteIfExists(temporary);
        }
        System.out.println("Snapshot exported. " + snapshot.counts());
    }
}
