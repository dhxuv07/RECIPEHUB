package com.recipeapp.servlet;

import com.recipeapp.auth.AccountSessions;
import com.recipeapp.exception.RecipeNotFoundException;
import com.recipeapp.exception.UnauthorizedException;
import com.recipeapp.model.Recipe;
import com.recipeapp.model.RecipeStatus;
import jakarta.servlet.http.HttpServletRequest;

import java.util.Optional;

final class RecipeAccess {
    static final String ID = "[^/]{1,255}";

    private RecipeAccess() {
    }

    static String userId(HttpServletRequest request) {
        return AccountSessions.userId(request.getSession(false));
    }

    static Recipe visibleRecipe(Optional<Recipe> record, HttpServletRequest request) {
        Recipe recipe = record.orElseThrow(() -> new RecipeNotFoundException("Recipe not found"));
        var session = request.getSession(false);
        String viewer = AccountSessions.userId(session);
        boolean admin = viewer != null && "ADMIN".equals(session.getAttribute("USER_ROLE"));
        if (recipe.getStatus() != RecipeStatus.APPROVED && !recipe.getAuthorId().equals(viewer) && !admin) {
            throw new UnauthorizedException("This recipe is only visible to its owner and administrators");
        }
        return recipe;
    }
}
