package com.recipeapp.util;

import com.google.gson.JsonObject;
import com.recipeapp.model.Recipe;
import org.junit.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class ServletJsonTest {
    @Test
    public void serializesRecipeTimestampAsAnIso8601String() {
        Recipe recipe = new Recipe();
        recipe.setCreatedAt(Instant.parse("2026-01-02T03:04:05.678Z"));

        JsonObject json = ServletJson.GSON.toJsonTree(List.of(recipe))
            .getAsJsonArray().get(0).getAsJsonObject();

        assertTrue(json.getAsJsonPrimitive("createdAt").isString());
        assertEquals("2026-01-02T03:04:05.678Z", json.get("createdAt").getAsString());
    }
}
