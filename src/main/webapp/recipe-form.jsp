<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" isELIgnored="true" %>
<%
    if (!Boolean.TRUE.equals(session.getAttribute("AUTHENTICATED"))) {
        response.sendRedirect(request.getContextPath() + "/login.jsp");
        return;
    }
%>
<% String requestedId = request.getParameter("id"); boolean editRecipe = requestedId != null && !requestedId.isBlank(); %>
<%@ include file="/WEB-INF/jspf/setup.jspf" %>
<!doctype html>
<html lang="en">
<head>
    <title>Recipe workbench · Recipe Sharing Platform</title>
    <%@ include file="/WEB-INF/jspf/head.jspf" %>
    <script defer src="<%= uiPath %>/js/recipe-form.js"></script>
</head>
<body data-context="<%= uiPath %>">
<%@ include file="/WEB-INF/jspf/navigation.jspf" %>
<main class="shell page form-page" id="main" tabindex="-1" data-edit="<%= editRecipe %>">
    <header class="page-heading compact">
        <h1><%= editRecipe ? "Edit recipe" : "Create a recipe" %></h1>
        <p class="lede">Write the ingredients and method the way you would explain them to another cook.</p>
    </header>
    <p id="loadingRecipe" class="notice" role="status" hidden>Loading recipe…</p>
    <p id="errorAlert" class="notice notice-error" role="alert" hidden></p>
    <p id="successAlert" class="notice notice-success" role="status" hidden></p>
    <form id="recipeForm" class="section-stack">
        <section class="panel form-panel">
            <h2>Recipe details</h2>
            <div class="form-grid">
                <div class="field">
                <label for="title">Recipe title</label>
                <input id="title" name="title" type="text" minlength="3" maxlength="200" required placeholder="e.g. Lemon and herb roast chicken">
            </div>
                <div class="field"><label for="category">Category</label>
                    <select id="category" name="category" required><option value="">Select a category</option>
                        <option>Breakfast</option>
                <option>Lunch</option>
                <option>Dinner</option>
                <option>Dessert</option>
                <option>Appetizer</option>
                <option>Side Dish</option>
                <option>Salad</option>
                <option>Soup</option>
                <option>Beverage</option>
                <option>Other</option>
                    </select>
                </div>
                <div class="field full-span"><label for="description">Description <span class="hint">(optional)</span></label>
                    <textarea id="description" name="description" rows="3" maxlength="500"></textarea></div>
                <div class="field full-span"><label for="imageUrl">Image URL <span class="hint">(optional)</span></label>
                    <input id="imageUrl" name="imageUrl" type="url" placeholder="https://example.com/recipe.jpg"></div>
            </div>
        </section>
        <section class="panel form-panel">
            <h2>Ingredients</h2>
            <div class="line-items" id="ingredientsList"></div>
            <div class="actions"><button class="button button-subtle" id="addIngredient" type="button">Add ingredient</button></div>
        </section>
        <section class="panel form-panel">
            <h2>Method</h2>
            <div class="line-items" id="instructionsList"></div>
            <div class="actions"><button class="button button-subtle" id="addInstruction" type="button">Add step</button></div>
        </section>
        <div class="actions form-actions">
            <button class="button button-primary" id="saveRecipe" type="submit"><%= editRecipe ? "Save changes" : "Create recipe" %></button>
            <a class="button button-subtle" href="<%= uiPath %><%= editRecipe ? "/my-recipes.jsp" : "/recipes.jsp" %>">Cancel</a>
        </div>
    </form>
</main>
<%@ include file="/WEB-INF/jspf/footer.jspf" %>
</body>
</html>
