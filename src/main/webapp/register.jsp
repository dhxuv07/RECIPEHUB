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
    <title>Create an account · Recipe Sharing Platform</title>
    <%@ include file="/WEB-INF/jspf/head.jspf" %>
    <script defer src="<%= uiPath %>/js/account.js?v=admin-panel"></script>
</head>
<body data-context="<%= uiPath %>">
<%@ include file="/WEB-INF/jspf/navigation.jspf" %>
<main class="shell page account-grid" id="main" tabindex="-1">
    <div class="account-intro page-heading compact">
        <h1>Create an account</h1>
        <p class="lede">Join other home cooks to share recipes, ratings, and cooking notes.</p>
        <p>Already registered? <a href="<%= uiPath %>/login.jsp">Sign in</a></p>
    </div>
    <form class="panel account-form" method="post" action="<%= uiPath %>/auth/register" id="registerForm" aria-label="Create an account">
        <div class="field">
                <label for="name">Full name</label>
                <input id="name" name="name" type="text" autocomplete="name" maxlength="120" required>
            </div>
        <div class="field">
                <label for="email">Email</label>
                <input id="email" name="email" type="email" autocomplete="email" maxlength="320" required>
            </div>
        <div class="field">
                <label for="password">Password</label>
                <input id="password" name="password" type="password" autocomplete="new-password" aria-describedby="password-hint" minlength="6" maxlength="128" required>
            </div>
        <p class="hint" id="password-hint">Use at least six characters.</p>
        <ul class="requirements" aria-label="Password suggestions">
            <li class="requirement" id="req-length">Six characters</li>
            <li class="requirement" id="req-uppercase">Uppercase letter</li>
            <li class="requirement" id="req-lowercase">Lowercase letter</li>
            <li class="requirement" id="req-number">Number</li>
        </ul>
        <div class="field">
                <label for="confirmPassword">Confirm password</label>
                <input id="confirmPassword" name="confirmPassword" type="password" autocomplete="new-password" maxlength="128" required>
            </div>
        <p id="errorAlert" class="notice notice-error" role="alert" hidden></p>
        <p id="successAlert" class="notice notice-success" role="status" hidden></p>
        <p class="notice loading-spinner" role="status" hidden>Creating your account…</p>
        <button class="button button-primary" id="registerBtn" type="submit">Create account</button>
    </form>
</main>
<%@ include file="/WEB-INF/jspf/footer.jspf" %>
</body>
</html>
