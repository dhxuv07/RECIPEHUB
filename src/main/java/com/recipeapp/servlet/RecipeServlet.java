package com.recipeapp.servlet;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.recipeapp.exception.ValidationException;
import com.recipeapp.model.Recipe;
import com.recipeapp.model.RecipeStatus;
import com.recipeapp.repository.jdbc.JdbcActivityLogRepository;
import com.recipeapp.repository.jdbc.JdbcRecipeRepository;
import com.recipeapp.repository.jdbc.MySqlDataSource;
import com.recipeapp.service.RecipeService;
import com.recipeapp.service.impl.ActivityLogServiceImpl;
import com.recipeapp.service.impl.RecipeServiceImpl;
import com.recipeapp.util.ServletJson;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@WebServlet("/recipe/*")
public class RecipeServlet extends HttpServlet {
    private static final Logger logger = LoggerFactory.getLogger(RecipeServlet.class);
    private RecipeService recipeService;

    @Override
    public void init() {
        var source = MySqlDataSource.fromEnvironment();
        recipeService = new RecipeServiceImpl(new JdbcRecipeRepository(source),
                new ActivityLogServiceImpl(new JdbcActivityLogRepository(source)));
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String path = request.getPathInfo();
        String userId = RecipeAccess.userId(request);
        try {
            if (path == null || "/".equals(path) || "/list".equals(path)) {
                var recipes = approvedRecipes(request.getParameter("search"), request.getParameter("category"));
                ServletJson.success(response, 200, Map.of("recipes", recipes));
            } else if ("/my-recipes".equals(path)) {
                if (userId == null) {
                    ServletJson.error(response, 401, "Sign in to view your recipes");
                    return;
                }
                ServletJson.success(response, 200, Map.of("recipes", recipeService.getRecipesByUser(userId)));
            } else if (path.matches("/" + RecipeAccess.ID)) {
                var recipe = RecipeAccess.visibleRecipe(recipeService.getRecipeById(path.substring(1)), request);
                ServletJson.success(response, 200, Map.of("recipe", recipe));
            } else {
                ServletJson.error(response, 400, "Invalid recipe request");
            }
        } catch (RuntimeException failure) {
            ServletJson.failure(response, logger, "reading recipes", failure);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String userId = RecipeAccess.userId(request);
        if (userId == null) {
            ServletJson.error(response, 401, "Sign in to save or delete a recipe");
            return;
        }

        String path = request.getPathInfo();
        try {
            if ("/create".equals(path)) {
                var recipe = recipeService.createRecipe(readRecipe(request), userId);
                ServletJson.success(response, 201, Map.of("recipe", recipe, "message", "Recipe created successfully"));
            } else if (path != null && path.matches("/" + RecipeAccess.ID + "/update")) {
                Recipe recipe = readRecipe(request);
                recipe.setId(path.split("/")[1]);
                var updated = recipeService.updateRecipe(recipe, userId);
                ServletJson.success(response, 200, Map.of("recipe", updated, "message", "Recipe updated successfully"));
            } else if (path != null && path.matches("/" + RecipeAccess.ID + "/delete")) {
                recipeService.deleteRecipe(path.split("/")[1], userId);
                ServletJson.success(response, 200, Map.of("message", "Recipe deleted successfully"));
            } else {
                ServletJson.error(response, 400, "Invalid recipe request");
            }
        } catch (RuntimeException failure) {
            ServletJson.failure(response, logger, "saving or deleting a recipe", failure);
        }
    }

    private List<Recipe> approvedRecipes(String search, String category) {
        if (search != null && !search.isBlank()) {
            return recipeService.searchRecipes(search.strip()).stream()
                    .filter(recipe -> recipe.getStatus() == RecipeStatus.APPROVED)
                    .filter(recipe -> category == null || category.isBlank() || category.strip().equals(recipe.getCategory()))
                    .toList();
        }
        if (category != null && !category.isBlank()) {
            return recipeService.filterByCategory(category.strip()).stream()
                    .filter(recipe -> recipe.getStatus() == RecipeStatus.APPROVED)
                    .toList();
        }
        return recipeService.getApprovedRecipes();
    }

    private static Recipe readRecipe(HttpServletRequest request) throws IOException {
        JsonObject body = ServletJson.readObject(request);
        Recipe recipe = new Recipe();
        String title = ServletJson.text(body.get("title"), "Recipe title", 200);
        if (title.length() < 3) {
            throw new ValidationException("Recipe title must be at least 3 characters");
        }
        recipe.setTitle(title);
        recipe.setDescription(ServletJson.text(body.get("description"), "Description", 500));
        recipe.setCategory(ServletJson.text(body.get("category"), "Category", 255));
        recipe.setImageUrl(imageUrl(ServletJson.text(body.get("imageUrl"), "Image URL", 8192)));
        recipe.setIngredients(lines(body.get("ingredients"), "ingredient", 200));
        recipe.setInstructions(lines(body.get("instructions"), "instruction", 500));
        return recipe;
    }

    private static String imageUrl(String value) {
        if (value.isEmpty()) {
            return null;
        }
        try {
            URI url = URI.create(value);
            if (url.getHost() != null && ("https".equalsIgnoreCase(url.getScheme())
                    || "http".equalsIgnoreCase(url.getScheme()))) {
                return value;
            }
        } catch (IllegalArgumentException malformed) {
            // Use the same field error for malformed and unsupported URLs.
        }
        throw new ValidationException("Enter a valid HTTP or HTTPS image URL");
    }

    private static List<String> lines(JsonElement field, String label, int maxLength) {
        if (field == null || !field.isJsonArray() || field.getAsJsonArray().isEmpty()) {
            throw new ValidationException("Add at least one " + label);
        }
        List<String> values = new ArrayList<>();
        for (JsonElement entry : field.getAsJsonArray()) {
            String line = ServletJson.text(entry, "Each " + label, maxLength);
            if (line.isEmpty()) {
                throw new ValidationException("Enter text for each " + label);
            }
            values.add(line);
        }
        return values;
    }
}
