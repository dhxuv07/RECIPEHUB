<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" isELIgnored="true" %>

<%@ include file="/WEB-INF/jspf/setup.jspf" %>
<!doctype html>
<html lang="en">
<head>
    <title>Discover · Recipe Sharing Platform</title>
    <%@ include file="/WEB-INF/jspf/head.jspf" %>
    <script defer src="<%= uiPath %>/js/discover.js"></script>
</head>
<body data-context="<%= uiPath %>">
<%@ include file="/WEB-INF/jspf/navigation.jspf" %>
<main class="shell page" id="main" tabindex="-1">
    <header class="page-heading">
        <h1>Discover recipes</h1>
        <p class="lede">Browse the community cookbook by recipe name or category.</p>
    </header>
    <form class="search-form" id="recipeSearch" role="search">
        <div class="field"><label for="searchInput">Search recipes</label>
            <input id="searchInput" type="search" placeholder="Recipe title or keyword"></div>
        <div class="field"><label for="categoryFilter">Category</label>
            <select id="categoryFilter">
                <option value="">All categories</option>
                <option>Italian</option>
                <option>Mexican</option>
                <option>Asian</option>
                <option>Indian</option>
                <option>American</option>
                <option>Mediterranean</option>
                <option>Vegetarian</option>
                <option>Vegan</option>
                <option>Dessert</option>
                <option>Breakfast</option>
                <option>Lunch</option>
                <option>Dinner</option>
            </select>
        </div>
        <button class="button button-primary" id="searchBtn" type="submit">Search</button>
    </form>
    <p class="results-meta" id="resultsCount" role="status"></p>
    <p class="notice" id="loadingSpinner" role="status" hidden>Loading recipes…</p>
    <section class="state" id="signInState" hidden>
        <h2>Sign in to browse recipes</h2>
        <p>Discover is available to signed-in cooks.</p>
        <a class="button button-primary" href="<%= uiPath %>/login.jsp">Sign in</a>
    </section>
    <section class="state" id="searchError" hidden>
        <h2>Recipes are unavailable</h2>
        <p id="searchErrorText" role="alert"></p>
        <button class="button button-subtle" type="button" id="retrySearch">Try again</button>
    </section>
    <section class="state" id="noRecipes" hidden>
        <h2>No matching recipes</h2>
        <p>Try another search term or clear the category filter.</p>
        <button class="button button-subtle" type="button" id="clearSearch">Clear filters</button>
    </section>
    <div class="recipe-grid" id="recipesContainer"></div>
</main>
<%@ include file="/WEB-INF/jspf/footer.jspf" %>
</body>
</html>
