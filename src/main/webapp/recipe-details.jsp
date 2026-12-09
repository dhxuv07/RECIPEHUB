<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" isELIgnored="true" %>

<%@ include file="/WEB-INF/jspf/setup.jspf" %>
<!doctype html>
<html lang="en">
<head>
    <title>Recipe · Recipe Sharing Platform</title>
    <%@ include file="/WEB-INF/jspf/head.jspf" %>
    <script defer src="<%= uiPath %>/js/recipe-details.js?v=phase3c"></script>
</head>
<body data-context="<%= uiPath %>">
<%@ include file="/WEB-INF/jspf/navigation.jspf" %>
<main class="shell page section-stack" id="main" tabindex="-1"
    data-user="<%= uiSignedIn ? uiText(session.getAttribute("USER_ID")) : "" %>">
    <a href="<%= uiPath %>/recipes.jsp">← Discover recipes</a>
    <p class="notice" role="status" id="loadingSpinner" hidden>Loading recipe…</p>
    <section class="state" id="recipeError" hidden>
        <h1 id="errorTitle">Recipe unavailable</h1>
        <p id="errorMessage" role="alert"></p>
        <a class="button button-primary" id="recipeSignIn" href="<%= uiPath %>/login.jsp" hidden>Sign in</a>
    </section>
    <article class="section-stack" id="recipeContent" hidden>
        <div class="recipe-intro">
            <header class="page-heading">
                <p class="eyebrow" id="categoryBadge"></p>
                <h1 id="recipeTitle"></h1>
                <p class="lede" id="recipeDescription"></p>
                <p class="recipe-notes" id="recipeNotes" hidden></p>
                <div id="statusInfo" hidden></div>
                <div class="actions" id="editDeleteButtons" hidden></div>
            </header>
            <div class="recipe-photo" id="imageContainer"><span>No recipe photo</span></div>
        </div>
        <div class="cook-grid">
            <section class="panel" aria-labelledby="ingredients-title">
                <h2 id="ingredients-title">Ingredients</h2>
                <ul class="recipe-list ingredients-list" id="ingredientsList"></ul>
            </section>
            <section class="panel" aria-labelledby="steps-title">
                <h2 id="steps-title">Method</h2>
                <ol class="recipe-list steps-list" id="instructionsList"></ol>
            </section>
        </div>
        <div class="engagement">
            <section class="panel stack" aria-labelledby="rating-title">
                <h2 id="rating-title">Ratings</h2>
                <p class="muted" id="ratingSummary" role="status">Loading ratings…</p>
                <% if (uiSignedIn) { %>
                <form id="ratingForm" class="stack">
                    <fieldset class="rating-options"><legend>Your rating out of 5</legend>
                        <div class="rating-group" id="ratingStars">
                            <% for (int rating = 1; rating <= 5; rating++) { %>
                                <label><input type="radio" name="score" value="<%= rating %>" required> <%= rating %></label>
                            <% } %>
                        </div>
                    </fieldset>
                    <button class="button button-primary" id="submitRatingBtn" type="submit">Submit rating</button>
                    <p class="notice" role="status" id="ratingFeedback" hidden></p>
                </form>
                <% } %>
            </section>
            <section class="panel stack" aria-labelledby="comments-title">
                <h2 id="comments-title">Cooking notes</h2>
                <p class="muted" id="commentsState" role="status">Loading comments…</p>
                <ul class="comment-list" id="commentsList"></ul>
                <% if (uiSignedIn) { %>
                <form class="stack" id="commentForm">
                    <div class="field"><label for="commentText">Your comment</label>
                        <textarea id="commentText" rows="3" required></textarea></div>
                    <button class="button button-primary" id="submitCommentBtn" type="submit">Post comment</button>
                    <p class="notice" role="status" id="commentFeedback" hidden></p>
                </form>
                <% } %>
            </section>
        </div>
    </article>
    <%@ include file="/WEB-INF/jspf/delete-dialog.jspf" %>
</main>
<%@ include file="/WEB-INF/jspf/footer.jspf" %>
</body>
</html>
