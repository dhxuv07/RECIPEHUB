<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%
    if (com.recipeapp.auth.AccountSessions.userId(session) != null) {
        response.sendRedirect(request.getContextPath() + com.recipeapp.auth.AccountSessions.dashboardPath(session));
        return;
    }
%>
<%@ include file="/WEB-INF/jspf/setup.jspf" %>
<!doctype html>
<html lang="en">
<head>
    <title>Sign in · Recipe Sharing Platform</title>
    <%@ include file="/WEB-INF/jspf/head.jspf" %>
    <script defer src="<%= uiPath %>/js/account.js?v=admin-panel"></script>
</head>
<body data-context="<%= uiPath %>">
<%@ include file="/WEB-INF/jspf/navigation.jspf" %>
<main class="shell page account-grid" id="main" tabindex="-1">
    <div class="account-intro page-heading compact">
        <h1>Sign in</h1>
        <p class="lede">Find recipes to cook and pick up where you left off.</p>
        <p>New here? <a href="<%= uiPath %>/register.jsp">Create an account</a></p>
    </div>
    <form class="panel account-form" method="post" action="<%= uiPath %>/auth/login" id="loginForm" aria-label="Sign in">
        <div class="field">
                <label for="email">Email</label>
                <input id="email" name="email" type="email" autocomplete="email" maxlength="320" required>
            </div>
        <div class="field">
                <label for="password">Password</label>
                <input id="password" name="password" type="password" autocomplete="current-password" maxlength="128" required>
            </div>
        <p id="errorAlert" class="notice notice-error" role="alert" hidden></p>
        <p id="successAlert" class="notice notice-success" role="status" hidden></p>
        <p class="notice loading-spinner" role="status" hidden>Signing in…</p>
        <button class="button button-primary" id="loginBtn" type="submit">Sign in</button>
    </form>
</main>
<%@ include file="/WEB-INF/jspf/footer.jspf" %>
</body>
</html>
