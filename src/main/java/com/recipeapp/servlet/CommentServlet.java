package com.recipeapp.servlet;

import com.google.gson.JsonObject;
import com.recipeapp.exception.CommentNotFoundException;
import com.recipeapp.exception.UnauthorizedException;
import com.recipeapp.exception.ValidationException;
import com.recipeapp.model.Comment;
import com.recipeapp.repository.RecipeRepository;
import com.recipeapp.repository.jdbc.JdbcActivityLogRepository;
import com.recipeapp.repository.jdbc.JdbcCommentRepository;
import com.recipeapp.repository.jdbc.JdbcRecipeRepository;
import com.recipeapp.repository.jdbc.MySqlDataSource;
import com.recipeapp.service.CommentService;
import com.recipeapp.service.impl.ActivityLogServiceImpl;
import com.recipeapp.service.impl.CommentServiceImpl;
import com.recipeapp.util.ServletJson;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;

@WebServlet("/comment/*")
public class CommentServlet extends HttpServlet {
    private static final Logger logger = LoggerFactory.getLogger(CommentServlet.class);
    private CommentService commentService;
    private RecipeRepository recipes;

    @Override
    public void init() {
        var source = MySqlDataSource.fromEnvironment();
        recipes = new JdbcRecipeRepository(source);
        commentService = new CommentServiceImpl(new JdbcCommentRepository(source),
                new ActivityLogServiceImpl(new JdbcActivityLogRepository(source)));
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String path = request.getPathInfo();
        if (path == null || !path.matches("/recipe/" + RecipeAccess.ID)) {
            ServletJson.error(response, 400, "Invalid comment request");
            return;
        }
        try {
            String recipeId = path.substring("/recipe/".length());
            RecipeAccess.visibleRecipe(recipes.findById(recipeId), request);
            ServletJson.success(response, 200, Map.of("comments", commentService.getCommentsForRecipe(recipeId)));
        } catch (RuntimeException failure) {
            ServletJson.failure(response, logger, "reading comments", failure);
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String userId = RecipeAccess.userId(request);
        if (userId == null) {
            ServletJson.error(response, 401, "Sign in to post or manage comments");
            return;
        }
        String path = request.getPathInfo();
        try {
            if (path == null || "/".equals(path)) {
                JsonObject body = ServletJson.readObject(request);
                String recipeId = ServletJson.text(body.get("recipeId"), "Recipe ID", 255);
                if (recipeId.isEmpty()) {
                    throw new ValidationException("Choose a recipe to comment on");
                }
                RecipeAccess.visibleRecipe(recipes.findById(recipeId), request);
                Comment comment = new Comment();
                comment.setRecipeId(recipeId);
                comment.setUserId(userId);
                comment.setContent(content(body));
                var created = commentService.addComment(comment);
                ServletJson.success(response, 201, Map.of("comment", created, "message", "Comment added successfully"));
            } else if (path.matches("/" + RecipeAccess.ID + "/update")) {
                Comment comment = ownComment(path.split("/")[1], userId);
                RecipeAccess.visibleRecipe(recipes.findById(comment.getRecipeId()), request);
                comment.setContent(content(ServletJson.readObject(request)));
                var updated = commentService.updateComment(comment, userId);
                ServletJson.success(response, 200, Map.of("comment", updated, "message", "Comment updated successfully"));
            } else if (path.matches("/" + RecipeAccess.ID + "/delete")) {
                // Authors can remove their own comments even after a recipe goes back to review.
                commentService.deleteComment(path.split("/")[1], userId);
                ServletJson.success(response, 200, Map.of("message", "Comment deleted successfully"));
            } else {
                ServletJson.error(response, 400, "Invalid comment request");
            }
        } catch (RuntimeException failure) {
            ServletJson.failure(response, logger, "saving or deleting a comment", failure);
        }
    }

    private Comment ownComment(String id, String userId) {
        Comment comment = commentService.getCommentById(id)
                .orElseThrow(() -> new CommentNotFoundException("Comment not found"));
        if (!comment.getUserId().equals(userId)) {
            throw new UnauthorizedException("You can only edit your own comments");
        }
        return comment;
    }

    private static String content(JsonObject body) {
        String content = ServletJson.text(body.has("content") ? body.get("content") : body.get("text"),
                "Cooking note", 65535);
        if (content.isEmpty()) {
            throw new ValidationException("Enter a cooking note");
        }
        if (content.getBytes(StandardCharsets.UTF_8).length > 65535) {
            throw new ValidationException("The cooking note is too long");
        }
        return content;
    }
}
