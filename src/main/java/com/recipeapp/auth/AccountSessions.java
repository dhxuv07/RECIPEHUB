package com.recipeapp.auth;

import com.recipeapp.model.Role;
import com.recipeapp.model.User;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;

public final class AccountSessions {
    private AccountSessions() {
    }

    public static HttpSession signIn(HttpServletRequest request, User user) {
        HttpSession session = request.getSession(true);
        request.changeSessionId();
        session.setAttribute("MYSQL_ACCOUNT", true);
        populate(session, user);
        return session;
    }

    public static void populate(HttpSession session, User user) {
        session.setAttribute("USER_ID", user.getId());
        session.setAttribute("USER_EMAIL", user.getEmail());
        session.setAttribute("USER_NAME", user.getName());
        session.setAttribute("USER_ROLE", user.getRole().name());
        session.setAttribute("AUTHENTICATED", true);
    }

    public static String userId(HttpSession session) {
        if (session != null && Boolean.TRUE.equals(session.getAttribute("MYSQL_ACCOUNT"))
                && Boolean.TRUE.equals(session.getAttribute("AUTHENTICATED"))
                && session.getAttribute("USER_ID") instanceof String id) {
            return id;
        }
        return null;
    }

    public static boolean isAdmin(HttpSession session) {
        return userId(session) != null && Role.ADMIN.name().equals(session.getAttribute("USER_ROLE"));
    }

    public static String dashboardPath(HttpSession session) {
        return isAdmin(session) ? "/admin/dashboard.jsp" : "/user/dashboard.jsp";
    }
}
