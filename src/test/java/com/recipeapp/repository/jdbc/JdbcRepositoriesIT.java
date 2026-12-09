package com.recipeapp.repository.jdbc;

import com.recipeapp.auth.PasswordAccounts;
import com.recipeapp.exception.DatabaseException;
import com.recipeapp.exception.RecipeConflictException;
import com.recipeapp.exception.UnauthorizedException;
import com.recipeapp.exception.ValidationException;
import com.recipeapp.migration.LegacyMigrationException;
import com.recipeapp.migration.LegacySnapshot;
import com.recipeapp.model.ActivityLog;
import com.recipeapp.model.ActivityType;
import com.recipeapp.model.AppSetting;
import com.recipeapp.model.Comment;
import com.recipeapp.model.Rating;
import com.recipeapp.model.Recipe;
import com.recipeapp.model.RecipeStatus;
import com.recipeapp.model.Role;
import com.recipeapp.model.User;
import com.recipeapp.service.impl.ActivityLogServiceImpl;
import com.recipeapp.service.impl.CommentServiceImpl;
import com.recipeapp.service.impl.RatingServiceImpl;
import com.recipeapp.service.impl.RecipeServiceImpl;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import javax.sql.DataSource;

import java.io.InputStreamReader;
import java.io.StringReader;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.time.temporal.ChronoUnit;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class JdbcRepositoriesIT {
    private static final Instant CREATED = Instant.parse("2026-10-01T09:14:22.123456Z");
    private static final Instant UPDATED = Instant.parse("2026-10-02T10:15:23.654321Z");
    private static final String UID = "firebase_UID-01";
    private static final String RECIPE_ID = "recipe-string-01";

    private DataSource dataSource;
    private Connection fixture;
    private String schema;
    private boolean ownsTables;
    private JdbcUserRepository users;
    private JdbcRecipeRepository recipes;
    private JdbcCommentRepository comments;
    private JdbcRatingRepository ratings;
    private JdbcActivityLogRepository activity;
    private JdbcSettingsRepository settings;

    @Before
    public void migrateFreshSchema() throws Exception {
        dataSource = MySqlDataSource.fromEnvironment();
        fixture = dataSource.getConnection();
        schema = fixture.getCatalog();
        if (schema == null || schema.isBlank()) {
            throw new IllegalStateException("Select a dedicated empty MySQL database in RECIPE_DB_URL");
        }
        // The session holds this lock until teardown closes it.
        try (PreparedStatement lock = fixture.prepareStatement(
                "SELECT GET_LOCK(SHA2(CONCAT(DATABASE(), ?), 256), 0)")) {
            lock.setString(1, ":recipe-jdbc-it");
            try (var result = lock.executeQuery()) {
                if (!result.next() || result.getInt(1) != 1) {
                    throw new IllegalStateException("MySQL integration database is already in use");
                }
            }
        }
        try (PreparedStatement check = fixture.prepareStatement(
                "SELECT 1 FROM information_schema.tables WHERE table_schema = ? LIMIT 1")) {
            check.setString(1, schema);
            try (var result = check.executeQuery()) {
                if (result.next()) {
                    throw new IllegalStateException("Use a dedicated empty MySQL integration database");
                }
            }
        }

        String migration;
        try (var resource = Objects.requireNonNull(
                getClass().getResourceAsStream("/db/migration/V001__initial_schema.sql"), "initial migration")) {
            migration = new String(resource.readAllBytes(), StandardCharsets.UTF_8);
        }
        ownsTables = true;
        // V001 contains plain, semicolon-delimited DDL. MySQL commits DDL independently.
        for (String ddl : migration.split(";")) {
            if (!ddl.isBlank()) {
                try (PreparedStatement statement = fixture.prepareStatement(ddl)) {
                    statement.execute();
                }
            }
        }

        users = new JdbcUserRepository(dataSource);
        recipes = new JdbcRecipeRepository(dataSource);
        comments = new JdbcCommentRepository(dataSource);
        ratings = new JdbcRatingRepository(dataSource);
        activity = new JdbcActivityLogRepository(dataSource);
        settings = new JdbcSettingsRepository(dataSource);
    }

    @After
    public void dropTestTables() throws SQLException {
        if (fixture == null) {
            return;
        }
        try (Connection connection = fixture) {
            if (ownsTables) {
                for (String table : List.of("user_credentials", "settings", "activity_logs", "ratings", "comments",
                        "recipe_instructions", "recipe_ingredients", "recipes", "users")) {
                    try (PreparedStatement statement = connection.prepareStatement("DROP TABLE IF EXISTS " + table)) {
                        statement.execute();
                    }
                }
            }
        }
    }

    @Test
    public void migrationCreatesEightEmptyTables() throws SQLException {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement("""
                     SELECT table_name FROM information_schema.tables
                     WHERE table_schema = ? AND table_type = 'BASE TABLE'
                     ORDER BY table_name
                     """)) {
            statement.setString(1, schema);
            try (var rows = statement.executeQuery()) {
                List<String> tables = new ArrayList<>();
                while (rows.next()) {
                    tables.add(rows.getString(1));
                }
                assertEquals(List.of("activity_logs", "comments", "ratings", "recipe_ingredients",
                        "recipe_instructions", "recipes", "settings", "users"), tables);
            }
        }
        assertEquals(0, users.count());
        assertEquals(0, recipes.count());
        assertEquals(0, comments.count());
        assertEquals(0, ratings.count());
        assertEquals(0, activity.count());
        assertEquals(0, settings.count());
        assertThrows(DatabaseException.class, () -> users.update(
                new User(UID, "Missing", "missing@example.test", Role.USER, true, null, null)));
        assertThrows(DatabaseException.class, () -> recipes.update(sampleRecipe()));
        assertThrows(DatabaseException.class, () -> comments.update(
                new Comment("missing", RECIPE_ID, UID, "Missing", null, null)));
        assertThrows(DatabaseException.class, () -> ratings.update(
                new Rating("missing", RECIPE_ID, UID, 1, null, null)));
        assertThrows(DatabaseException.class, () -> settings.update(
                new AppSetting("missing", "missing", "Missing", null, null, null)));
        assertTrue(users.findById("missing").isEmpty());
        assertTrue(recipes.findByAuthorId("missing").isEmpty());
        users.delete("missing");
        recipes.delete("missing");
    }

    @Test
    public void userAndRecipeRoundTripWithOriginalIdsAndOrderedChildren() {
        createOwnerAndRecipe();
        User user = users.findByEmail("owner@example.test").orElseThrow();
        assertEquals(UID, user.getId());
        assertTrue(users.findById("firebase_uid-01").isEmpty());
        assertEquals(Role.USER, user.getRole());
        assertTrue(user.isActive());
        assertEquals(CREATED, user.getCreatedAt());
        assertEquals(UPDATED, user.getUpdatedAt());
        assertEquals(List.of(user), users.findAll());
        assertTrue(users.existsByEmail("owner@example.test"));
        assertFalse(users.existsByEmail("OWNER@example.test"));
        user.setRole(Role.ADMIN);
        user.setActive(false);
        users.update(user);
        assertEquals(Role.ADMIN, users.findById(UID).orElseThrow().getRole());
        assertFalse(users.findById(UID).orElseThrow().isActive());
        assertEquals(CREATED, user.getCreatedAt());

        Recipe recipe = recipes.findById(RECIPE_ID).orElseThrow();
        assertEquals(UID, recipe.getAuthorId());
        assertEquals(RecipeStatus.PENDING, recipe.getStatus());
        assertEquals(CREATED, recipe.getCreatedAt());
        assertEquals(UPDATED, recipe.getUpdatedAt());
        assertEquals(List.of("zest", "salt", "zest"), recipe.getIngredients());
        assertEquals(List.of("Mix", "Bake"), recipe.getInstructions());
        assertNull(recipe.getImageUrl());
        assertEquals(List.of(recipe), recipes.findAll());
        assertEquals(List.of(recipe), recipes.findPending());
        assertEquals(List.of(recipe), recipes.findByAuthorId(UID));
        assertEquals(List.of(recipe), recipes.findByCategory("Dessert"));
        assertEquals(List.of(recipe), recipes.searchByTitle("100% _PEEL"));
        assertTrue(recipes.searchByTitle("100% XPeel").isEmpty());
        assertEquals(0, recipes.countByStatus(RecipeStatus.APPROVED));

        recipe.setStatus(RecipeStatus.APPROVED);
        recipe.setTitle("Updated lemon peel");
        recipe.setIngredients(List.of("salt", "zest"));
        recipe.setInstructions(List.of("Bake", "Cool"));
        recipe.setCreatedAt(null);
        recipes.update(recipe);
        Recipe stored = recipes.findApproved().getFirst();
        assertEquals("Updated lemon peel", stored.getTitle());
        assertEquals(List.of("salt", "zest"), stored.getIngredients());
        assertEquals(List.of("Bake", "Cool"), stored.getInstructions());
        assertEquals(CREATED, stored.getCreatedAt());
        assertEquals(recipe.getUpdatedAt(), stored.getUpdatedAt());
        assertTrue(stored.getUpdatedAt().isAfter(UPDATED));
        assertTrue(recipes.findPending().isEmpty());
        assertEquals(1, recipes.countByStatus(RecipeStatus.APPROVED));
    }

    @Test
    public void utcTimestampsKeepMicrosecondsBeyond2038() throws SQLException {
        Instant future = Instant.parse("2042-01-02T03:04:05.678901234Z");
        activity.create(new ActivityLog("future", "system", ActivityType.SETTINGS_UPDATED, null, future));
        assertEquals(future.truncatedTo(ChronoUnit.MICROS), activity.findById("future").orElseThrow().getTimestamp());
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(
                     "SELECT CAST(occurred_at AS CHAR) FROM activity_logs WHERE id = ?")) {
            statement.setString(1, "future");
            try (var rows = statement.executeQuery()) {
                assertTrue(rows.next());
                assertEquals("2042-01-02 03:04:05.678901", rows.getString(1));
            }
        }
    }

    @Test
    public void failedRecipeCreateRollsBackParentAndBothChildTables() throws SQLException {
        createOwner();
        Recipe recipe = sampleRecipe();
        recipe.setInstructions(Arrays.asList("Mix", null));
        assertDatabaseError(1048, () -> recipes.create(recipe));
        assertTrue(recipes.findById(RECIPE_ID).isEmpty());
        assertEquals(0, tableCount("SELECT count(*) FROM recipe_ingredients"));
        assertEquals(0, tableCount("SELECT count(*) FROM recipe_instructions"));
    }

    @Test
    public void failedRecipeUpdateRestoresParentAndChildren() {
        createOwnerAndRecipe();
        Recipe recipe = recipes.findById(RECIPE_ID).orElseThrow();
        recipe.setTitle("This update must roll back");
        recipe.setStatus(RecipeStatus.APPROVED);
        recipe.setIngredients(List.of("New ingredient"));
        recipe.setInstructions(Arrays.asList("New step", null));
        assertDatabaseError(1048, () -> recipes.update(recipe));
        Recipe stored = recipes.findById(RECIPE_ID).orElseThrow();
        assertEquals("Lemon 100% _Peel", stored.getTitle());
        assertEquals(RecipeStatus.PENDING, stored.getStatus());
        assertEquals(UPDATED, stored.getUpdatedAt());
        assertEquals(List.of("zest", "salt", "zest"), stored.getIngredients());
        assertEquals(List.of("Mix", "Bake"), stored.getInstructions());
    }

    @Test
    public void constraintsRejectMissingReferencesAndInvalidValues() {
        createOwnerAndRecipe();
        Recipe missingAuthor = sampleRecipe();
        missingAuthor.setId("missing-author-recipe");
        missingAuthor.setAuthorId("absent-uid");
        assertDatabaseError(1452, () -> recipes.create(missingAuthor));
        assertDatabaseError(1452, () -> comments.create(
                new Comment("comment", "absent-recipe", UID, "Cooking note", null, null)));

        SQLException invalidScore = assertThrows(SQLException.class, () -> execute("""
                INSERT INTO ratings (id, recipe_id, user_id, score, created_at, updated_at)
                VALUES (?, ?, ?, ?, ?, ?)
                """, "bad-score", RECIPE_ID, UID, 6, CREATED, CREATED));
        assertEquals(3819, invalidScore.getErrorCode());
        assertEquals(3819, assertThrows(SQLException.class,
                () -> execute("UPDATE users SET role = ? WHERE id = ?", "unknown", UID)).getErrorCode());
        assertEquals(3819, assertThrows(SQLException.class,
                () -> execute("UPDATE recipes SET status = ? WHERE id = ?", "unknown", RECIPE_ID)).getErrorCode());
        assertEquals(0, ratings.count());
    }

    @Test
    public void uniqueRatingAndServiceUpdateKeepIdAndCreationTime() {
        createOwnerAndRecipe();
        assertEquals(0.0, ratings.calculateAverageRating(RECIPE_ID), 0.0);
        ratings.create(new Rating("legacy-rating-id", RECIPE_ID, UID, 2, CREATED, CREATED));
        assertDatabaseError(1062, () -> ratings.create(
                new Rating("different-rating-id", RECIPE_ID, UID, 3, null, null)));
        assertEquals(1, ratings.countByRecipeId(RECIPE_ID));

        var service = new RatingServiceImpl(ratings, new ActivityLogServiceImpl(activity));
        Rating revised = service.submitRating(new Rating(
                Rating.generateId(RECIPE_ID, UID), RECIPE_ID, UID, 5, null, null));

        Rating stored = ratings.findByRecipeAndUser(RECIPE_ID, UID).orElseThrow();
        assertEquals("legacy-rating-id", revised.getId());
        assertEquals("legacy-rating-id", stored.getId());
        assertEquals(5, stored.getScore());
        assertEquals(CREATED, stored.getCreatedAt());
        assertTrue(stored.getUpdatedAt().isAfter(CREATED));
        assertEquals(stored.getUpdatedAt(), revised.getUpdatedAt());
        assertEquals(5.0, ratings.calculateAverageRating(RECIPE_ID), 0.0);
        assertEquals(List.of(stored), ratings.findByRecipeId(RECIPE_ID));
        assertEquals(List.of(stored), ratings.findByUserId(UID));
        assertEquals(1, ratings.count());
    }

    @Test
    public void commentsActivityAndSettingsRoundTripAndRespectDeletionRules() throws SQLException {
        createOwnerAndRecipe();
        Comment comment = comments.create(new Comment("comment-01", RECIPE_ID, UID, "Less salt", CREATED, null));
        comment.setContent("A pinch of salt");
        comments.update(comment);
        assertEquals("A pinch of salt", comments.findById("comment-01").orElseThrow().getContent());
        assertEquals(CREATED, comment.getCreatedAt());
        assertEquals(List.of(comment), comments.findByRecipeId(RECIPE_ID));
        assertEquals(List.of(comment), comments.findByUserId(UID));
        assertEquals(1, comments.countByRecipeId(RECIPE_ID));

        activity.create(new ActivityLog("system-log", "legacy-system-actor", ActivityType.SETTINGS_UPDATED, null, CREATED));
        activity.create(new ActivityLog("user-log", UID, ActivityType.RECIPE_CREATED, "Created recipe", UPDATED));
        assertEquals(UPDATED, activity.findById("user-log").orElseThrow().getTimestamp());
        assertEquals("user-log", activity.findRecent(1).getFirst().getId());
        assertEquals("system-log", activity.findByActionType(ActivityType.SETTINGS_UPDATED).getFirst().getId());

        AppSetting setting = settings.create(new AppSetting("setting-01", "moderation", "manual", null, CREATED, UID));
        assertDatabaseError(1062, () -> settings.create(
                new AppSetting("setting-02", "moderation", "other", null, null, null)));
        assertEquals(CREATED, settings.findById("setting-01").orElseThrow().getUpdatedAt());
        setting.setValue("queued");
        setting.setUpdatedBy("legacy-system-actor");
        settings.update(setting);
        assertTrue(settings.existsByKey("moderation"));
        assertEquals("queued", settings.findByKey("moderation").orElseThrow().getValue());
        assertEquals(List.of(setting), settings.findAll());
        assertEquals(1, settings.count());

        ratings.create(new Rating(Rating.generateId(RECIPE_ID, UID), RECIPE_ID, UID, 4, null, null));
        assertDatabaseError(1451, () -> users.delete(UID));
        recipes.delete(RECIPE_ID);
        assertTrue(comments.findById("comment-01").isEmpty());
        assertEquals(0, ratings.count());
        assertEquals(0, tableCount("SELECT count(*) FROM recipe_ingredients"));
        assertEquals(0, tableCount("SELECT count(*) FROM recipe_instructions"));
        users.delete(UID);
        assertEquals("user-log", activity.findByUserId(UID).getFirst().getId());
        assertEquals("legacy-system-actor", settings.findByKey("moderation").orElseThrow().getUpdatedBy());
        settings.delete("setting-01");
        assertFalse(settings.existsByKey("moderation"));
    }

    @Test
    public void recipeWorkflowUsesOneStoreForOwnershipModerationAndEngagement() {
        users.create(new User(UID, "Owner", "owner@example.test", Role.USER, true, CREATED, CREATED));
        String reviewer = "review-user";
        users.create(new User(reviewer, "Reviewer", "reviewer@example.test", Role.USER, true, CREATED, CREATED));
        var activityService = new ActivityLogServiceImpl(activity);
        var recipeService = new RecipeServiceImpl(recipes, activityService);
        var commentService = new CommentServiceImpl(comments, activityService);
        var ratingService = new RatingServiceImpl(ratings, activityService);

        Recipe invalid = new Recipe();
        invalid.setAuthorId(reviewer);
        invalid.setTitle("Skillet bread");
        invalid.setCategory("Side Dish");
        invalid.setIngredients(List.of("Flour", "Water"));
        invalid.setInstructions(List.of());
        assertThrows(ValidationException.class, () -> recipeService.createRecipe(invalid, UID));
        assertEquals(0, recipes.count());
        assertEquals(0, activity.count());

        Recipe draft = new Recipe(null, reviewer, "Skillet bread", null, "Side Dish",
                List.of("Flour", "Water"), List.of("Mix", "Bake"), "https://example.test/bread.jpg", null, null, null);
        Recipe saved = recipeService.createRecipe(draft, UID);
        String recipeId = saved.getId();
        assertFalse(recipeId.isBlank());
        assertEquals(UID, saved.getAuthorId());
        assertEquals(RecipeStatus.PENDING, saved.getStatus());
        assertEquals(List.of(saved), recipeService.getRecipesByUser(UID));
        assertTrue(recipeService.getRecipesByUser(reviewer).isEmpty());
        assertTrue(recipeService.getApprovedRecipes().isEmpty());

        Recipe edit = recipes.findById(recipeId).orElseThrow();
        Instant oldVersion = edit.getUpdatedAt();
        assertEquals(List.of("Flour", "Water"), edit.getIngredients());
        assertEquals(List.of("Mix", "Bake"), edit.getInstructions());
        assertEquals("https://example.test/bread.jpg", edit.getImageUrl());
        edit.setTitle("Herbed skillet bread");
        edit.setIngredients(List.of("Flour", "Water", "Rosemary"));
        assertThrows(UnauthorizedException.class, () -> recipeService.updateRecipe(edit, reviewer));
        assertThrows(UnauthorizedException.class, () -> recipeService.deleteRecipe(recipeId, reviewer));
        recipeService.updateRecipe(edit, UID);
        assertThrows(RecipeConflictException.class, () -> recipes.updateIfUnchanged(saved, oldVersion));
        assertEquals(List.of("Flour", "Water", "Rosemary"),
                recipes.findById(recipeId).orElseThrow().getIngredients());

        recipeService.approveRecipe(recipeId);
        assertEquals(List.of(recipeId), recipeService.getApprovedRecipes().stream().map(Recipe::getId).toList());
        assertEquals(RecipeStatus.APPROVED, recipes.findById(recipeId).orElseThrow().getStatus());
        Comment comment = new Comment();
        comment.setRecipeId(recipeId);
        comment.setUserId(reviewer);
        comment.setContent("Rosemary worked well.");
        Comment posted = commentService.addComment(comment);
        assertEquals(List.of(posted), comments.findByRecipeId(recipeId));
        Rating rating = new Rating();
        rating.setRecipeId(recipeId);
        rating.setUserId(reviewer);
        rating.setScore(4);
        var first = ratingService.submitRating(rating);
        String ratingId = first.getId();
        Instant ratingCreated = first.getCreatedAt();
        rating.setScore(5);
        var revised = ratingService.submitRating(rating);
        assertEquals(ratingId, revised.getId());
        assertEquals(ratingCreated, revised.getCreatedAt());
        assertEquals(1, ratings.countByRecipeId(recipeId));
        assertEquals(5.0, ratings.calculateAverageRating(recipeId), 0.0);

        Recipe approved = recipes.findById(recipeId).orElseThrow();
        approved.setTitle("Rosemary skillet bread");
        recipeService.updateRecipe(approved, UID);
        assertEquals(RecipeStatus.PENDING, recipes.findById(recipeId).orElseThrow().getStatus());
        assertTrue(recipeService.getApprovedRecipes().isEmpty());
        recipeService.deleteRecipe(recipeId, UID);
        assertTrue(recipes.findById(recipeId).isEmpty());
        assertTrue(comments.findByRecipeId(recipeId).isEmpty());
        assertEquals(0, ratings.countByRecipeId(recipeId));
    }

    @Test
    public void credentialsMigrationKeepsUsersAndRegistrationIsAtomic() throws Exception {
        createOwner();
        applyCredentialsMigration();
        assertTrue(users.findById(UID).isPresent());
        var repository = new JdbcAccountRepository(dataSource);
        assertTrue(repository.findForSignIn("owner@example.test").isEmpty());
        var accounts = new PasswordAccounts(repository);
        var secret = "Fixture-only-Password123".toCharArray();
        var user = accounts.register("Cookie Tester", " Test@Example.test ", secret);
        assertEquals(Role.USER, user.getRole());
        assertEquals(user.getId(), accounts.signIn("TEST@example.test", secret).orElseThrow().getId());
        assertTrue(accounts.signIn("test@example.test", "wrong-fixture".toCharArray()).isEmpty());
        assertThrows(PasswordAccounts.DuplicateEmailException.class,
                () -> accounts.register("Duplicate", "TEST@EXAMPLE.TEST", secret));
        var invalid = new User("invalid-credential", "Invalid", "invalid@example.test", Role.USER, true, null, null);
        assertDatabaseError(3819, () -> repository.create(invalid,
                new JdbcAccountRepository.Credential(new byte[16], new byte[0], 600_000)));
        assertTrue(users.findById(invalid.getId()).isEmpty());
        assertEquals(2, users.count());
        assertEquals(1, tableCount("SELECT count(*) FROM user_credentials"));
        users.changeName(user.getId(), "Updated name").orElseThrow();
        assertEquals("Updated name", accounts.signIn("test@example.test", secret).orElseThrow().getName());
        assertTrue(repository.promoteRegisteredAccount("test@example.test"));
        assertEquals(Role.ADMIN, users.findById(user.getId()).orElseThrow().getRole());
        users.changeActive(user.getId(), false).orElseThrow();
        assertTrue(accounts.signIn("test@example.test", secret).isEmpty());
        assertTrue(users.changeName(user.getId(), "Cannot update").isEmpty());
        users.changeActive(user.getId(), true).orElseThrow();
        assertEquals(Role.ADMIN, accounts.signIn("test@example.test", secret).orElseThrow().getRole());
    }

    @Test
    public void legacySnapshotDryRunRollsBackAndApplyPreservesAllSixCollections() throws Exception {
        applyCredentialsMigration();
        var exported = new StringWriter();
        legacySnapshot().write(exported);
        LegacySnapshot snapshot = LegacySnapshot.read(new StringReader(exported.toString()));
        var importer = new JdbcLegacyImporter(dataSource);
        importer.importSnapshot(snapshot, schema, false);
        assertImportTablesEmpty();

        importer.importSnapshot(snapshot, schema, true);
        String ownerId = "firebase_Fixture-Owner";
        String readerId = "firebase_Inactive-Reader";
        String recipeId = "legacy-recipe-01";
        Instant timestamp = Instant.parse("2025-03-01T10:15:30.123456Z");
        var owner = users.findById(ownerId).orElseThrow();
        assertEquals("legacy.owner@example.test", owner.getEmail());
        assertEquals(Role.ADMIN, owner.getRole());
        assertTrue(owner.isActive());
        assertFalse(users.findById(readerId).orElseThrow().isActive());
        assertEquals(timestamp, owner.getCreatedAt());

        var recipe = recipes.findById(recipeId).orElseThrow();
        assertEquals(ownerId, recipe.getAuthorId());
        assertEquals(RecipeStatus.APPROVED, recipe.getStatus());
        assertEquals("https://example.test/cake.jpg", recipe.getImageUrl());
        assertEquals(List.of("Orange zest", "Flour", "Orange zest"), recipe.getIngredients());
        assertEquals(List.of("Mix ingredients.", "Bake the cake."), recipe.getInstructions());
        assertEquals(timestamp, recipe.getCreatedAt());
        assertEquals(Instant.parse("2025-03-02T10:15:31.963421Z"), recipe.getUpdatedAt());

        var comment = comments.findByRecipeId(recipeId).getFirst();
        assertEquals("legacy-comment-01", comment.getId());
        assertEquals(readerId, comment.getUserId());
        var rating = ratings.findByRecipeAndUser(recipeId, readerId).orElseThrow();
        assertEquals("legacy-rating-original-id", rating.getId());
        assertEquals(4, rating.getScore());
        assertEquals(timestamp, rating.getCreatedAt());
        assertEquals("system", activity.findById("legacy-activity-01").orElseThrow().getUserId());
        assertEquals("legacy-setting-01", settings.findByKey("allowComments").orElseThrow().getId());
        assertEquals(0, tableCount("SELECT count(*) FROM user_credentials"));

        assertThrows(LegacyMigrationException.class, () -> importer.importSnapshot(snapshot, schema, true));
        assertEquals(2, users.count());
        assertEquals(1, recipes.count());
    }

    @Test
    public void legacySnapshotRejectsWrongTargetAndRollsBackDuplicateOrMissingRatingReferences() throws Exception {
        applyCredentialsMigration();
        LegacySnapshot snapshot = legacySnapshot();
        var importer = new JdbcLegacyImporter(dataSource);
        assertThrows(LegacyMigrationException.class, () -> importer.importSnapshot(snapshot, schema + "_wrong", false));
        assertImportTablesEmpty();

        var first = snapshot.ratings().getFirst();
        var duplicate = new Rating("duplicate-pair", first.getRecipeId(), first.getUserId(), 1, CREATED, UPDATED);
        var orphan = new Rating("missing-recipe", "orphan", first.getUserId(), 1, CREATED, UPDATED);
        for (Rating bad : List.of(duplicate, orphan)) {
            var invalid = new LegacySnapshot(1, snapshot.projectId(), snapshot.users(), snapshot.recipes(),
                    snapshot.comments(), List.of(first, bad), snapshot.activityLogs(), snapshot.settings());
            var failure = assertThrows(LegacyMigrationException.class,
                    () -> importer.importSnapshot(invalid, schema, true));
            assertTrue(failure.getMessage().startsWith("ratings entry 2:"));
            assertImportTablesEmpty();
        }

        var secondUser = new User("duplicate-email", "Another owner", "LEGACY.OWNER@example.test",
                Role.USER, true, CREATED, UPDATED);
        var conflict = new LegacySnapshot(1, snapshot.projectId(),
                List.of(snapshot.users().getFirst(), secondUser), List.of(), List.of(), List.of(), List.of(), List.of());
        var failure = assertThrows(LegacyMigrationException.class,
                () -> importer.importSnapshot(conflict, schema, true));
        assertTrue(failure.getMessage().startsWith("users entry 2:"));
        assertImportTablesEmpty();
    }

    @Test
    public void localCredentialsKeepLegacyUidAndCannotReplaceAnExistingPassword() throws Exception {
        applyCredentialsMigration();
        new JdbcLegacyImporter(dataSource).importSnapshot(legacySnapshot(), schema, true);
        var accounts = new PasswordAccounts(new JdbcAccountRepository(dataSource));
        var secret = "Sample-only-Password44".toCharArray();
        var other = "Different-sample-Password45".toCharArray();
        String ownerId = "firebase_Fixture-Owner";
        try {
            assertTrue(accounts.signIn("legacy.owner@example.test", secret).isEmpty());
            assertFalse(accounts.provisionLegacyAccount("firebase_Inactive-Reader", secret));
            assertTrue(accounts.provisionLegacyAccount(ownerId, secret));
            assertFalse(accounts.provisionLegacyAccount(ownerId, other));
            assertTrue(accounts.signIn("legacy.owner@example.test", other).isEmpty());
            var user = accounts.signIn("LEGACY.OWNER@example.test", secret).orElseThrow();
            assertEquals(ownerId, user.getId());
            assertEquals(Role.ADMIN, user.getRole());
            assertEquals(ownerId, recipes.findById("legacy-recipe-01").orElseThrow().getAuthorId());
        } finally {
            Arrays.fill(secret, '\0');
            Arrays.fill(other, '\0');
        }
    }

    @Test
    public void operatorCanResetAnActiveAdministratorPasswordWithoutChangingTheAccount() throws Exception {
        applyCredentialsMigration();
        var repository = new JdbcAccountRepository(dataSource);
        var accounts = new PasswordAccounts(repository);
        var original = java.util.UUID.randomUUID().toString().toCharArray();
        var changed = java.util.UUID.randomUUID().toString().toCharArray();
        String email = "reset-admin@example.test";
        try {
            var user = accounts.register("Reset candidate", email, original);
            assertFalse(accounts.resetAdminPassword(email, changed));
            assertTrue(repository.promoteRegisteredAccount(email));
            assertTrue(accounts.resetAdminPassword(email, changed));
            assertTrue(accounts.signIn(email, original).isEmpty());
            var admin = accounts.signIn(email, changed).orElseThrow();
            assertEquals(user.getId(), admin.getId());
            assertEquals(Role.ADMIN, admin.getRole());
            users.changeActive(user.getId(), false).orElseThrow();
            assertFalse(accounts.resetAdminPassword(email, original));
        } finally {
            Arrays.fill(original, '\0');
            Arrays.fill(changed, '\0');
        }
    }

    private void assertImportTablesEmpty() throws SQLException {
        for (String table : List.of("users", "user_credentials", "recipes", "recipe_ingredients",
                "recipe_instructions", "comments", "ratings", "activity_logs", "settings")) {
            assertEquals(table, 0, tableCount("SELECT count(*) FROM " + table));
        }
    }

    private LegacySnapshot legacySnapshot() throws Exception {
        try (var resource = Objects.requireNonNull(getClass().getResourceAsStream("/migration/legacy-snapshot.json"));
             var reader = new InputStreamReader(resource, StandardCharsets.UTF_8)) {
            return LegacySnapshot.read(reader);
        }
    }

    private void applyCredentialsMigration() throws Exception {
        try (var migration = Objects.requireNonNull(
                getClass().getResourceAsStream("/db/migration/V002__user_credentials.sql"))) {
            execute(new String(migration.readAllBytes(), StandardCharsets.UTF_8));
        }
    }

    private void createOwner() {
        users.create(new User(UID, "Recipe Owner", "owner@example.test", Role.USER, true, CREATED, UPDATED));
    }

    private void createOwnerAndRecipe() {
        createOwner();
        recipes.create(sampleRecipe());
    }

    private static Recipe sampleRecipe() {
        return new Recipe(RECIPE_ID, UID, "Lemon 100% _Peel", null, "Dessert",
                List.of("zest", "salt", "zest"), List.of("Mix", "Bake"), null, RecipeStatus.PENDING, CREATED, UPDATED);
    }

    private static void assertDatabaseError(int expected, Runnable operation) {
        DatabaseException failure = assertThrows(DatabaseException.class, operation::run);
        assertTrue(failure.getCause() instanceof SQLException);
        assertEquals(expected, ((SQLException) failure.getCause()).getErrorCode());
    }

    private void execute(String sql, Object... values) throws SQLException {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {
            JdbcRepository.bind(statement, values);
            statement.executeUpdate();
        }
    }

    private long tableCount(String sql) throws SQLException {
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             var rows = statement.executeQuery()) {
            assertTrue(rows.next());
            return rows.getLong(1);
        }
    }
}
