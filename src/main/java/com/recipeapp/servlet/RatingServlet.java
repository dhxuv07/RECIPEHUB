package com.recipeapp.servlet;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.recipeapp.exception.ValidationException;
import com.recipeapp.model.Rating;
import com.recipeapp.repository.RecipeRepository;
import com.recipeapp.repository.jdbc.JdbcActivityLogRepository;
import com.recipeapp.repository.jdbc.JdbcRatingRepository;
import com.recipeapp.repository.jdbc.JdbcRecipeRepository;
import com.recipeapp.repository.jdbc.MySqlDataSource;
import com.recipeapp.service.RatingService;
import com.recipeapp.service.impl.ActivityLogServiceImpl;
import com.recipeapp.service.impl.RatingServiceImpl;
import com.recipeapp.util.ServletJson;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.Map;

@WebServlet("/rating/*")
public class RatingServlet extends HttpServlet {
    private static final Logger logger = LoggerFactory.getLogger(RatingServlet.class);
    private RatingService ratingService;
    private RecipeRepository recipes;

    @Override
    public void init() {
        var source = MySqlDataSource.fromEnvironment();
        recipes = new JdbcRecipeRepository(source);
        ratingService = new RatingServiceImpl(new JdbcRatingRepository(source),
                new ActivityLogServiceImpl(new JdbcActivityLogRepository(source)));
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String path = request.getPathInfo();
        if (path == null || !path.matches("/" + RecipeAccess.ID)) {
            ServletJson.error(response, 400, "Invalid rating request");
            return;
        }
        try {
            String recipeId = path.substring(1);
            RecipeAccess.visibleRecipe(recipes.findById(recipeId), request);
            ServletJson.success(response, 200, Map.of(
                    "recipeId", recipeId,
                    "averageRating", ratingService.calculateAverageRating(recipeId),
                    "ratingCount", ratingService.countRatingsForRecipe(recipeId)));
        } catch (RuntimeException failure) {
            ServletJson.failure(response, logger, "reading ratings", failure);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String userId = RecipeAccess.userId(request);
        if (userId == null) {
            ServletJson.error(response, 401, "Sign in to submit a rating");
            return;
        }
        String path = request.getPathInfo();
        if (path != null && !"/".equals(path)) {
            ServletJson.error(response, 400, "Invalid rating request");
            return;
        }
        try {
            JsonObject body = ServletJson.readObject(request);
            String recipeId = ServletJson.text(body.get("recipeId"), "Recipe ID", 255);
            if (recipeId.isEmpty()) {
                throw new ValidationException("Choose a recipe to rate");
            }
            int score = score(body.get("score"));
            RecipeAccess.visibleRecipe(recipes.findById(recipeId), request);
            Rating rating = new Rating();
            rating.setRecipeId(recipeId);
            rating.setUserId(userId);
            rating.setScore(score);
            Rating saved = ratingService.submitRating(rating);
            ServletJson.success(response, 201, Map.of("rating", saved, "message", "Rating saved"));
        } catch (RuntimeException failure) {
            ServletJson.failure(response, logger, "saving a rating", failure);
        }
    }

    private static int score(JsonElement field) {
        if (field != null && field.isJsonPrimitive() && field.getAsJsonPrimitive().isNumber()) {
            try {
                int score = field.getAsBigDecimal().intValueExact();
                if (score >= 1 && score <= 5) {
                    return score;
                }
            } catch (ArithmeticException | NumberFormatException invalid) {
                // The score must be a whole number in the allowed range.
            }
        }
        throw new ValidationException("Choose a whole-number rating from 1 to 5");
    }
}
