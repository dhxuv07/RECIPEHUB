<%@ page contentType="text/html; charset=UTF-8" pageEncoding="UTF-8" %>
<%
    String code = request.getParameter("code");
    String message = request.getParameter("message");
    if (code == null) code = "500";
    String codeDescription;
    String defaultMessage;
    switch (code) {
        case "403":
            codeDescription = "Access denied";
            defaultMessage = "You do not have permission to access this page.";
            break;
        case "404":
            codeDescription = "Page not found";
            defaultMessage = "The requested page could not be found.";
            break;
        case "500":
            codeDescription = "Something went wrong";
            defaultMessage = "The server could not complete the request.";
            break;
        case "401":
            codeDescription = "Sign in required";
            defaultMessage = "Sign in to access this page.";
            break;
        default:
            codeDescription = "The request could not be completed";
            defaultMessage = "Return home or go back to the previous page.";
    }
    if (message == null || message.isBlank()) message = defaultMessage;
%>
<%@ include file="/WEB-INF/jspf/setup.jspf" %>
<!doctype html>
<html lang="en">
<head>
    <title>Error · Recipe Sharing Platform</title>
    <%@ include file="/WEB-INF/jspf/head.jspf" %>
    
</head>
<body data-context="<%= uiPath %>">
<%@ include file="/WEB-INF/jspf/navigation.jspf" %>
<main class="shell page error-page" id="main" tabindex="-1">
    <header class="page-heading">
        <p class="eyebrow">Error <%= uiText(code) %></p>
        <h1><%= uiText(codeDescription) %></h1>
        <p class="lede"><%= uiText(message) %></p>
        <div class="actions">
            <a class="button button-primary" href="<%= uiPath %>/index.jsp">Back to home</a>
            <button class="button button-subtle" type="button" id="goBack" hidden>Go back</button>
        </div>
    </header>
</main>
<%@ include file="/WEB-INF/jspf/footer.jspf" %>
</body>
</html>
