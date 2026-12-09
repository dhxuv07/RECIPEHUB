<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" isELIgnored="true" %>
<%
    if (com.recipeapp.auth.AccountSessions.userId(session) == null) {
        response.sendRedirect(request.getContextPath() + "/login.jsp");
        return;
    }
%>
<%
    if (!com.recipeapp.auth.AccountSessions.isAdmin(session)) {
        response.sendRedirect(request.getContextPath() + "/error.jsp?code=403&message=Admin access required");
        return;
    }
    String requested = request.getParameter("section");
    String adminSection = "recipes".equals(requested) || "users".equals(requested) || "activity".equals(requested)
        ? requested : "overview";
    String sectionScript = "overview".equals(adminSection) ? "dashboard.js?v=phase3c" : "admin-" + adminSection + ".js?v=panel-1";
%>
<%@ include file="/WEB-INF/jspf/setup.jspf" %>
<!doctype html>
<html lang="en">
<head>
    <title>Admin dashboard · Recipe Sharing Platform</title>
    <%@ include file="/WEB-INF/jspf/head.jspf" %>
    <script defer src="<%= uiPath %>/js/<%= sectionScript %>"></script>
</head>
<body data-context="<%= uiPath %>">
<%@ include file="/WEB-INF/jspf/navigation.jspf" %>
<main class="shell page workspace" id="main" tabindex="-1"
      data-user="<%= uiText(com.recipeapp.auth.AccountSessions.userId(session)) %>">
    <%@ include file="/WEB-INF/jspf/admin-navigation.jspf" %>
    <% if ("recipes".equals(adminSection)) { %>
        <%@ include file="/WEB-INF/jspf/admin-recipes.jspf" %>
    <% } else if ("users".equals(adminSection)) { %>
        <%@ include file="/WEB-INF/jspf/admin-users.jspf" %>
    <% } else if ("activity".equals(adminSection)) { %>
        <%@ include file="/WEB-INF/jspf/admin-activity.jspf" %>
    <% } else { %>
    <div class="section-stack">
        <header class="page-heading compact"><h1>Admin dashboard</h1><p class="lede">Review recipes, manage accounts, and check recent activity.</p></header>
        <section class="stack" id="adminStats" aria-labelledby="stats-title">
            <h2 id="stats-title">Platform statistics</h2>
            <p class="muted" id="statsState" role="status">Loading platform totals…</p>
            <dl class="metrics"><div class="metric"><dt>Users</dt><dd id="totalUsers">—</dd></div><div class="metric"><dt>Recipes</dt><dd id="totalRecipes">—</dd></div><div class="metric"><dt>Pending review</dt><dd id="pendingRecipes">—</dd></div><div class="metric"><dt>Ratings</dt><dd id="totalRatings">—</dd></div></dl>
        </section>
        <section aria-labelledby="admin-actions"><h2 id="admin-actions">Quick actions</h2><ul class="action-list"><li><a href="<%= uiPath %>/admin/dashboard.jsp?section=users">Manage users<span class="arrow" aria-hidden="true">→</span></a></li><li><a href="<%= uiPath %>/admin/dashboard.jsp?section=recipes">Review recipes<span class="arrow" aria-hidden="true">→</span></a></li><li><a href="<%= uiPath %>/admin/dashboard.jsp?section=activity">View activity log<span class="arrow" aria-hidden="true">→</span></a></li></ul></section>
    </div>
    <% } %>
</main>
<%@ include file="/WEB-INF/jspf/footer.jspf" %>
</body>
</html>
