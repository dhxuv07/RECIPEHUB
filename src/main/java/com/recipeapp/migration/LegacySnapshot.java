package com.recipeapp.migration;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonDeserializer;
import com.google.gson.JsonParseException;
import com.google.gson.JsonPrimitive;
import com.google.gson.JsonSerializer;
import com.recipeapp.model.ActivityLog;
import com.recipeapp.model.AppSetting;
import com.recipeapp.model.Comment;
import com.recipeapp.model.Rating;
import com.recipeapp.model.Recipe;
import com.recipeapp.model.User;

import java.io.Reader;
import java.io.Writer;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Objects;

public record LegacySnapshot(int version, String projectId, List<User> users, List<Recipe> recipes,
                             List<Comment> comments, List<Rating> ratings, List<ActivityLog> activityLogs,
                             List<AppSetting> settings) {
    private static final Gson JSON = new GsonBuilder()
            .registerTypeAdapter(Instant.class,
                    (JsonSerializer<Instant>) (value, type, context) -> new JsonPrimitive(value.toString()))
            .registerTypeAdapter(Instant.class,
                    (JsonDeserializer<Instant>) (value, type, context) -> {
                        if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) {
                            throw new JsonParseException("Expected an ISO-8601 timestamp");
                        }
                        try {
                            return Instant.parse(value.getAsString());
                        } catch (DateTimeParseException malformed) {
                            throw new JsonParseException("Expected an ISO-8601 timestamp", malformed);
                        }
                    })
            .serializeNulls()
            .setPrettyPrinting()
            .create();

    public LegacySnapshot {
        if (version != 1 || projectId == null || projectId.isBlank()) {
            throw new LegacyMigrationException("Expected a version 1 snapshot with a source project ID");
        }
        users = required(users, "users");
        recipes = required(recipes, "recipes");
        comments = required(comments, "comments");
        ratings = required(ratings, "ratings");
        activityLogs = required(activityLogs, "activityLogs");
        settings = required(settings, "settings");
    }

    public static LegacySnapshot read(Reader reader) {
        LegacySnapshot snapshot = JSON.fromJson(reader, LegacySnapshot.class);
        if (snapshot == null) {
            throw new LegacyMigrationException("The snapshot file is empty");
        }
        return snapshot;
    }

    public void write(Writer writer) {
        JSON.toJson(this, writer);
    }

    public String counts() {
        return "users=%d recipes=%d comments=%d ratings=%d activityLogs=%d settings=%d".formatted(
                users.size(), recipes.size(), comments.size(), ratings.size(), activityLogs.size(), settings.size());
    }

    private static <T> List<T> required(List<T> records, String collection) {
        if (records == null || records.stream().anyMatch(Objects::isNull)) {
            throw new LegacyMigrationException("Expected a list of records for " + collection);
        }
        return List.copyOf(records);
    }
}
