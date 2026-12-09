package com.recipeapp.servlet;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonSyntaxException;
import com.recipeapp.util.ServletJson;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.net.URI;

final class AccountHttp {
    private AccountHttp() {
    }

    static boolean requireSameOrigin(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String origin = request.getHeader("Origin");
        if (origin == null) {
            return true;
        }
        try {
            URI site = URI.create(origin);
            int port = site.getPort() < 0 ? ("https".equals(request.getScheme()) ? 443 : 80) : site.getPort();
            if (request.getScheme().equalsIgnoreCase(site.getScheme())
                    && request.getServerName().equalsIgnoreCase(site.getHost()) && request.getServerPort() == port) {
                return true;
            }
        } catch (IllegalArgumentException ignored) {
            // Reject a malformed Origin just like a different origin.
        }
        error(response, HttpServletResponse.SC_FORBIDDEN, "Request must come from this site");
        return false;
    }

    static JsonObject body(HttpServletRequest request) throws IOException {
        String type = request.getContentType();
        if (type == null || !"application/json".equalsIgnoreCase(type.split(";", 2)[0].strip())) {
            throw new IllegalArgumentException("Send a JSON request");
        }
        request.setCharacterEncoding("UTF-8");
        char[] raw = new char[8193];
        try {
            int length = 0;
            var reader = request.getReader();
            while (length < raw.length) {
                int count = reader.read(raw, length, raw.length - length);
                if (count < 0) {
                    break;
                }
                length += count;
            }
            if (length > 8192) {
                throw new IllegalArgumentException("Account request is too large");
            }
            return JsonParser.parseString(new String(raw, 0, length)).getAsJsonObject();
        } catch (JsonSyntaxException | IllegalStateException failure) {
            throw new IllegalArgumentException("Enter valid account details");
        } finally {
            java.util.Arrays.fill(raw, '\0');
        }
    }

    static String field(JsonObject body, String name) {
        var value = body.get(name);
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString()) {
            throw new IllegalArgumentException("Enter valid account details");
        }
        return value.getAsString();
    }

    static void success(HttpServletResponse response, int status, String key, Object value) throws IOException {
        JsonObject body = new JsonObject();
        body.addProperty("success", true);
        if (key != null) {
            body.add(key, ServletJson.GSON.toJsonTree(value));
        }
        write(response, status, body);
    }

    static void error(HttpServletResponse response, int status, String message) throws IOException {
        JsonObject body = new JsonObject();
        body.addProperty("error", message);
        write(response, status, body);
    }

    private static void write(HttpServletResponse response, int status, JsonObject body) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json; charset=UTF-8");
        response.setHeader("Cache-Control", "no-store");
        response.getWriter().write(body.toString());
    }
}
