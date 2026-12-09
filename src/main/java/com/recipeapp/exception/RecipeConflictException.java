package com.recipeapp.exception;

public class RecipeConflictException extends RuntimeException {
    public RecipeConflictException() {
        super("The recipe changed while you were working. Reload it and try again.");
    }
}
