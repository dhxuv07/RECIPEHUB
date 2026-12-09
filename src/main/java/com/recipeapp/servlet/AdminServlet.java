package com.recipeapp.servlet;

import com.recipeapp.model.Recipe;
import com.recipeapp.model.RecipeStatus;
import com.recipeapp.repository.jdbc.JdbcActivityLogRepository;
import com.recipeapp.repository.jdbc.JdbcCommentRepository;
import com.recipeapp.repository.jdbc.JdbcRatingRepository;
import com.recipeapp.repository.jdbc.JdbcRecipeRepository;
import com.recipeapp.repository.jdbc.JdbcUserRepository;
import com.recipeapp.repository.jdbc.MySqlDataSource;
import com.recipeapp.service.AdminService;
import com.recipeapp.service.impl.ActivityLogServiceImpl;
import com.recipeapp.service.impl.AdminServiceImpl;
import com.recipeapp.service.impl.CommentServiceImpl;
import com.recipeapp.service.impl.RatingServiceImpl;
import com.recipeapp.service.impl.RecipeServiceImpl;
import com.recipeapp.service.impl.StatisticsServiceImpl;
import com.recipeapp.service.impl.UserServiceImpl;
import com.recipeapp.util.ServletJson;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.Comparator;
import java.util.Map;

/** Recipe moderation and dashboard APIs. RoleAuthorizationFilter requires the ADMIN role. */
@WebServlet("/admin/api/*")
public class AdminServlet extends HttpServlet {
    private static final Logger logger = LoggerFactory.getLogger(AdminServlet.class);
    private JdbcRecipeRepository recipes;
    private AdminService adminService;

    @Override
    public void init() {
        var source = MySqlDataSource.fromEnvironment();
        recipes = new JdbcRecipeRepository(source);
        var activity = new ActivityLogServiceImpl(new JdbcActivityLogRepository(source));
        var users = new UserServiceImpl(new JdbcUserRepository(source), activity);
        var recipeService = new RecipeServiceImpl(recipes, activity);
        var ratings = new RatingServiceImpl(new JdbcRatingRepository(source), activity);
        var comments = new CommentServiceImpl(new JdbcCommentRepository(source), activity);
        var statistics = new StatisticsServiceImpl(users, recipeService, ratings, comments);
        adminService = new AdminServiceImpl(recipeService, users, statistics, activity);
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String path = request.getPathInfo();
        try {
            if (path == null || "/".equals(path) || "/statistics".equals(path)) {
                ServletJson.success(response, 200, Map.of("statistics", adminService.getStatistics()));
            } else if ("/recipes".equals(path)) {
                var listing = recipes.findAll().stream()
                        .sorted(Comparator.comparing((Recipe recipe) -> recipe.getStatus() != RecipeStatus.PENDING)
                                .thenComparing(Recipe::getUpdatedAt, Comparator.reverseOrder()))
                        .toList();
                ServletJson.success(response, 200, Map.of("recipes", listing));
            } else if ("/activity".equals(path)) {
                ServletJson.success(response, 200, adminService.getRecentActivity(100));
            } else {
                ServletJson.error(response, 400, "Invalid administration request");
            }
        } catch (RuntimeException failure) {
            ServletJson.failure(response, logger, "reading recipe administration data", failure);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String path = request.getPathInfo();
        if (path == null || !path.matches("/recipes/" + RecipeAccess.ID + "/(approve|reject)")) {
            ServletJson.error(response, 400, "Invalid recipe moderation request");
            return;
        }
        String[] parts = path.split("/");
        try {
            if ("approve".equals(parts[3])) {
                adminService.approveRecipe(parts[2]);
                ServletJson.success(response, 200, Map.of("message", "Recipe approved"));
            } else {
                adminService.rejectRecipe(parts[2]);
                ServletJson.success(response, 200, Map.of("message", "Recipe rejected"));
            }
        } catch (RuntimeException failure) {
            ServletJson.failure(response, logger, "moderating a recipe", failure);
        }
    }
}
