<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%
    if (!Boolean.TRUE.equals(session.getAttribute("AUTHENTICATED"))) {
        response.sendRedirect(request.getContextPath() + "/login.jsp");
        return;
    }
%>
<%@ include file="/WEB-INF/jspf/setup.jspf" %>
<!doctype html>
<html lang="en">
<head>
    <title>Your dashboard · Recipe Sharing Platform</title>
    <%@ include file="/WEB-INF/jspf/head.jspf" %>
    <script defer src="<%= uiPath %>/js/dashboard.js?v=phase3c"></script>
</head>
<body data-context="<%= uiPath %>">
<%@ include file="/WEB-INF/jspf/navigation.jspf" %>
<main class="shell page workspace" id="main" tabindex="-1">
    <aside class="sidebar">
        <h2>Your kitchen</h2>
        <nav class="workspace-nav" aria-label="Your kitchen">
            <a href="<%= uiPath %>/user/dashboard.jsp" aria-current="page">Dashboard</a>
            <a href="<%= uiPath %>/recipes.jsp">Discover recipes</a>
            <a href="<%= uiPath %>/recipe-form.jsp">Create a recipe</a>
            <a href="<%= uiPath %>/my-recipes.jsp">View my recipes</a>
            <a href="<%= uiPath %>/profile.jsp">Edit profile</a>
        </nav>
    </aside>
    <div class="section-stack">
        <header class="page-heading compact"><h1>Your dashboard</h1><p class="lede">See where your recipes stand and get back to writing.</p></header>
        <section class="stack" aria-labelledby="status-title" id="userStats">
            <h2 id="status-title">Recipe status</h2>
            <p class="muted" id="statsState" role="status">Loading recipe totals…</p>
            <dl class="metrics"><div class="metric"><dt>Total recipes</dt><dd id="totalRecipes">—</dd></div><div class="metric"><dt>Approved</dt><dd id="approvedRecipes">—</dd></div><div class="metric"><dt>Pending review</dt><dd id="pendingRecipes">—</dd></div><div class="metric"><dt>Rejected</dt><dd id="rejectedRecipes">—</dd></div></dl>
        </section>
        <section aria-labelledby="links-title"><h2 id="links-title">Quick actions</h2><ul class="action-list"><li><a href="<%= uiPath %>/recipes.jsp">Discover recipes<span class="arrow" aria-hidden="true">→</span></a></li><li><a href="<%= uiPath %>/recipe-form.jsp">Create a recipe<span class="arrow" aria-hidden="true">→</span></a></li><li><a href="<%= uiPath %>/my-recipes.jsp">View my recipes<span class="arrow" aria-hidden="true">→</span></a></li><li><a href="<%= uiPath %>/profile.jsp">Edit profile<span class="arrow" aria-hidden="true">→</span></a></li></ul></section>
    </div>
</main>
<%@ include file="/WEB-INF/jspf/footer.jspf" %>
</body>
</html>
