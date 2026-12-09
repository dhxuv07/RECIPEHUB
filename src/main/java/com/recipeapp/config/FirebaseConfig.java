package com.recipeapp.config;

import com.google.auth.oauth2.ServiceAccountCredentials;
import com.google.cloud.firestore.Firestore;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.cloud.FirestoreClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;

/**
 * Firebase configuration and initialization class.
 * Initializes Firebase Admin SDK using environment-based credentials.
 * 
 * Requires GOOGLE_APPLICATION_CREDENTIALS environment variable to be set
 * to the path of the Firebase service-account JSON file.
 * 
 * The private key is NEVER hardcoded or logged.
 */
public class FirebaseConfig {
    private static final Logger logger = LoggerFactory.getLogger(FirebaseConfig.class);
    private static volatile Firestore firestore;

    /**
     * Initialize Firebase Admin SDK.
     * This method is idempotent - calling it multiple times is safe.
     * 
     * @throws RuntimeException if initialization fails
     */
    public static synchronized void initialize() {
        if (firestore != null) {
            return;
        }

        String credentialPath = System.getenv("GOOGLE_APPLICATION_CREDENTIALS");
        if (credentialPath == null || credentialPath.isBlank()) {
            throw new IllegalStateException("Set GOOGLE_APPLICATION_CREDENTIALS to the Firebase service-account JSON file.");
        }

        ServiceAccountCredentials credentials;
        try (InputStream stream = Files.newInputStream(Path.of(credentialPath))) {
            credentials = ServiceAccountCredentials.fromStream(stream);
        } catch (IOException | InvalidPathException e) {
            throw new IllegalStateException("Unable to load the service-account JSON from GOOGLE_APPLICATION_CREDENTIALS.");
        }

        String projectId = credentials.getProjectId();
        if (projectId == null || projectId.isBlank()) {
            throw new IllegalStateException("The Firebase service-account JSON must contain a project_id.");
        }
        FirebaseOptions options = FirebaseOptions.builder()
            .setCredentials(credentials)
            .setProjectId(projectId)
            .build();
        FirebaseApp app = FirebaseApp.getApps().stream()
            .filter(candidate -> FirebaseApp.DEFAULT_APP_NAME.equals(candidate.getName()))
            .findFirst()
            .orElseGet(() -> FirebaseApp.initializeApp(options));
        if (!projectId.equals(app.getOptions().getProjectId())) {
            throw new IllegalStateException("Firebase default app project differs from the service-account project.");
        }

        firestore = FirestoreClient.getFirestore(app);
        logger.info("Firebase Admin and Firestore initialized for project {}", projectId);
    }

    /**
     * Get the Firestore instance.
     * Initializes Firebase if not already done.
     * 
     * @return Firestore instance
     * @throws RuntimeException if Firebase is not properly configured
     */
    public static Firestore getFirestore() {
        if (firestore == null) {
            initialize();
        }
        return firestore;
    }

    /**
     * Check if Firebase is initialized.
     * 
     * @return true if initialized, false otherwise
     */
    public static boolean isInitialized() {
        return firestore != null;
    }
}
