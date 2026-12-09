<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" isELIgnored="true" %>

<%@ include file="/WEB-INF/jspf/setup.jspf" %>
<!doctype html>
<html lang="en">
<head>
    <title>My recipes · Recipe Sharing Platform</title>
    <%@ include file="/WEB-INF/jspf/head.jspf" %>
    <script defer src="<%= uiPath %>/js/my-recipes.js"></script>
</head>
<body data-context="<%= uiPath %>">
<%@ include file="/WEB-INF/jspf/navigation.jspf" %>
<main class="shell page section-stack" id="main" tabindex="-1">
    <header class="page-heading compact">
        <h1>My recipes</h1>
        <p class="lede">Edit your recipes and keep track of which ones are ready for Discover.</p>
        <div class="actions"><a class="button button-primary" href="<%= uiPath %>/recipe-form.jsp">Create recipe</a></div>
    </header>
    <dl class="metrics"><div class="metric"><dt>Total recipes</dt><dd id="totalCount">—</dd></div><div class="metric"><dt>Approved</dt><dd id="approvedCount">—</dd></div><div class="metric"><dt>Pending review</dt><dd id="pendingCount">—</dd></div><div class="metric"><dt>Rejected</dt><dd id="rejectedCount">—</dd></div></dl>
    <p class="notice" id="loadingSpinner" role="status" hidden>Loading your recipes…</p>
    <p id="listError" class="notice notice-error" role="alert" hidden></p>
    <section class="state" id="noRecipes" hidden>
        <h2>Your collection is empty</h2><p>Add the first recipe from your kitchen.</p>
        <a class="button button-subtle" href="<%= uiPath %>/recipe-form.jsp">Create a recipe</a>
    </section>
    <div id="recipesContainer" class="table-wrap" hidden>
        <table class="recipe-table" aria-label="My recipes">
            <thead><tr><th scope="col">Recipe</th><th scope="col">Category</th><th scope="col">Status</th>
                <th scope="col">Added</th><th scope="col">Rating</th><th scope="col">Comments</th><th scope="col">Actions</th></tr></thead>
            <tbody id="recipesBody"></tbody>
        </table>
    </div>
    <%@ include file="/WEB-INF/jspf/delete-dialog.jspf" %>
</main>
<%@ include file="/WEB-INF/jspf/footer.jspf" %>
</body>
</html>
