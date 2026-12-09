package com.recipeapp.util;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonPrimitive;
import com.google.gson.JsonSerializer;
import com.recipeapp.exception.CommentNotFoundException;
import com.recipeapp.exception.DatabaseException;
import com.recipeapp.exception.RecipeConflictException;
import com.recipeapp.exception.RecipeNotFoundException;
import com.recipeapp.exception.UnauthorizedException;
import com.recipeapp.exception.ValidationException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;

import java.io.IOException;
import java.io.Reader;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

public final class ServletJson {
    public static final Gson GSON = new GsonBuilder()
        .registerTypeAdapter(Instant.class,
            (JsonSerializer<Instant>) (instant, type, context) -> new JsonPrimitive(instant.toString()))
        .create();

    private static final int MAX_BODY_CHARS = 1024 * 1024;

    private ServletJson() {
    }

    public static boolean wantsJson(HttpServletRequest request) {
        String accept = request.getHeader("Accept");
        String path = request.getServletPath() + Objects.toString(request.getPathInfo(), "");
        return (accept != null && accept.contains("application/json"))
                || path.matches("/(recipe|comment|rating)(/.*)?")
                || path.equals("/admin/api") || path.startsWith("/admin/api/");
    }

    public static JsonObject readObject(HttpServletRequest request) throws IOException {
        String contentType = request.getContentType();
        if (contentType == null || !"application/json".equals(
                contentType.split(";", 2)[0].trim().toLowerCase(Locale.ROOT))) {
            throw new ValidationException("Send a JSON request");
        }
        request.setCharacterEncoding("UTF-8");
        Reader reader = request.getReader();
        StringBuilder body = new StringBuilder();
        char[] buffer = new char[4096];
        int count;
        while ((count = reader.read(buffer)) != -1) {
            if (body.length() + count > MAX_BODY_CHARS) {
                throw new ValidationException("Request is too large");
            }
            body.append(buffer, 0, count);
        }
        try {
            JsonObject result = GSON.fromJson(body.toString(), JsonObject.class);
            if (result != null) {
                return result;
            }
        } catch (JsonParseException malformed) {
            throw new ValidationException("Enter a valid JSON object");
        }
        throw new ValidationException("Enter a valid JSON object");
    }

    public static String text(JsonElement field, String label, int maxLength) {
        if (field == null || field.isJsonNull()) {
            return "";
        }
        if (!field.isJsonPrimitive() || !field.getAsJsonPrimitive().isString()) {
            throw new ValidationException(label + " must be text");
        }
        String value = field.getAsString().strip();
        if (value.length() > maxLength) {
            throw new ValidationException(label + " must be " + maxLength + " characters or fewer");
        }
        return value;
    }

    public static void success(HttpServletResponse response, int status, Map<String, ?> data) throws IOException {
        Map<String, Object> body = new LinkedHashMap<>(data);
        body.put("success", true);
        write(response, status, body);
    }

    public static void error(HttpServletResponse response, int status, String message) throws IOException {
        write(response, status, Map.of("success", false, "error", message));
    }

    public static void failure(HttpServletResponse response, Logger logger, String operation, RuntimeException failure)
            throws IOException {
        switch (failure) {
            case ValidationException e -> error(response, 400, e.getMessage());
            case UnauthorizedException e -> error(response, 403, e.getMessage());
            case RecipeNotFoundException e -> error(response, 404, "Recipe not found");
            case CommentNotFoundException e -> error(response, 404, "Comment not found");
            case RecipeConflictException e -> error(response, 409, e.getMessage());
            case DatabaseException e -> {
                logger.error("Database failure while {}", operation, e);
                error(response, 503, "The database is unavailable or could not complete the request. Try again.");
            }
            default -> {
                logger.error("Unexpected failure while {}", operation, failure);
                error(response, 500, "The request could not be completed");
            }
        }
    }

    private static void write(HttpServletResponse response, int status, Map<String, ?> body) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write(GSON.toJson(body));
    }
}
