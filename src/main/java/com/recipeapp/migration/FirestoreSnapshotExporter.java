package com.recipeapp.migration;

import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.FieldPath;
import com.google.cloud.firestore.Transaction;
import com.google.cloud.firestore.TransactionOptions;
import com.google.firebase.FirebaseApp;
import com.recipeapp.config.FirebaseConfig;
import com.recipeapp.util.FirestoreMapper;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import java.util.function.Function;

final class FirestoreSnapshotExporter {
    private FirestoreSnapshotExporter() {
    }

    static LegacySnapshot read(String expectedProject) throws Exception {
        FirebaseConfig.initialize();
        FirebaseApp app = FirebaseApp.getInstance();
        if (!expectedProject.equals(app.getOptions().getProjectId())) {
            throw new LegacyMigrationException("The service-account project does not match the requested source project");
        }

        try (Firestore firestore = FirebaseConfig.getFirestore()) {
            var options = TransactionOptions.createReadOnlyOptionsBuilder().build();
            return firestore.runTransaction(read -> new LegacySnapshot(1, expectedProject,
                    collection(read, firestore, "users", FirestoreMapper::mapToUser, user -> user.getId()),
                    collection(read, firestore, "recipes", FirestoreMapper::mapToRecipe, recipe -> recipe.getId()),
                    collection(read, firestore, "comments", FirestoreMapper::mapToComment, comment -> comment.getId()),
                    collection(read, firestore, "ratings", FirestoreMapper::mapToRating, rating -> rating.getId()),
                    collection(read, firestore, "activityLogs", FirestoreMapper::mapToActivityLog, log -> log.getId()),
                    collection(read, firestore, "settings", FirestoreMapper::mapToSetting, setting -> setting.getId())),
                    options).get();
        } catch (ExecutionException failure) {
            for (Throwable cause = failure.getCause(); cause != null; cause = cause.getCause()) {
                if (cause instanceof LegacyMigrationException problem) {
                    throw problem;
                }
            }
            throw new LegacyMigrationException("Firestore export failed. Check the source project and read permissions");
        }
    }

    private static <T> List<T> collection(Transaction read, Firestore firestore, String name,
                                           Function<DocumentSnapshot, T> mapper, Function<T, String> recordId)
            throws ExecutionException, InterruptedException {
        var rows = new ArrayList<T>();
        var documents = read.get(firestore.collection(name).orderBy(FieldPath.documentId())).get().getDocuments();
        for (DocumentSnapshot document : documents) {
            String position = name + " document " + (rows.size() + 1);
            T row;
            try {
                row = mapper.apply(document);
            } catch (RuntimeException invalid) {
                throw new LegacyMigrationException("Invalid Firestore data in " + position);
            }
            if (!document.getId().equals(recordId.apply(row))) {
                throw new LegacyMigrationException("The stored ID must match the document ID in " + position);
            }
            rows.add(row);
        }
        return rows;
    }
}
