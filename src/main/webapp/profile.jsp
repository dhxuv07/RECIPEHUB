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
    <title>Profile · Recipe Sharing Platform</title>
    <%@ include file="/WEB-INF/jspf/head.jspf" %>
    <script defer src="<%= uiPath %>/js/profile.js"></script>
</head>
<body data-context="<%= uiPath %>">
<%@ include file="/WEB-INF/jspf/navigation.jspf" %>
<main class="shell page account-grid" id="main" tabindex="-1">
    <header class="account-intro page-heading compact">
        <h1>Profile</h1>
        <dl class="profile-facts">
            <div><dt>Display name</dt><dd><%= uiText(session.getAttribute("USER_NAME")) %></dd></div>
            <div><dt>Email</dt><dd><%= uiText(session.getAttribute("USER_EMAIL")) %></dd></div>
            <div><dt>Account type</dt><dd><%= uiAdmin ? "Administrator" : "Member" %></dd></div>
        </dl>
    </header>
    <form class="panel account-form" id="profileForm">
        <h2>Edit profile</h2>
        <div class="field"><label for="name">Display name</label>
            <input id="name" name="name" type="text" value="<%= uiText(session.getAttribute("USER_NAME")) %>" autocomplete="name" required>
        </div>
        <p id="errorAlert" class="notice notice-error" role="alert" hidden></p>
        <p id="successAlert" class="notice notice-success" role="status" hidden></p>
        <div class="actions">
            <button class="button button-primary" type="submit" id="saveProfile">Save changes</button>
            <a class="button button-subtle" href="<%= uiPath %>/user/dashboard.jsp">Cancel</a>
        </div>
    </form>
</main>
<%@ include file="/WEB-INF/jspf/footer.jspf" %>
</body>
</html>
