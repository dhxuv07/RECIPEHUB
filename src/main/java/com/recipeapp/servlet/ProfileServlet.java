package com.recipeapp.servlet;

import com.recipeapp.auth.AccountSessions;
import com.recipeapp.auth.PasswordAccounts;
import com.recipeapp.exception.DatabaseException;
import com.recipeapp.model.ActivityType;
import com.recipeapp.repository.jdbc.JdbcActivityLogRepository;
import com.recipeapp.repository.jdbc.JdbcUserRepository;
import com.recipeapp.repository.jdbc.MySqlDataSource;
import com.recipeapp.service.ActivityLogService;
import com.recipeapp.service.impl.ActivityLogServiceImpl;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;

@WebServlet("/profile/*")
public class ProfileServlet extends HttpServlet {
    private JdbcUserRepository users;
    private ActivityLogService activity;

    @Override
    public void init() {
        var source = MySqlDataSource.fromEnvironment();
        users = new JdbcUserRepository(source);
        activity = new ActivityLogServiceImpl(new JdbcActivityLogRepository(source));
    }

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        String id = AccountSessions.userId(request.getSession(false));
        if (id == null) {
            AccountHttp.error(response, 401, "Sign in to view your profile");
            return;
        }
        try {
            var user = users.findById(id).filter(com.recipeapp.model.User::isActive);
            if (user.isEmpty()) {
                AccountHttp.error(response, 404, "Profile not found");
                return;
            }
            AccountHttp.success(response, 200, "user", user.get());
        } catch (DatabaseException failure) {
            AccountHttp.error(response, 503, "Profile service is unavailable");
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        if (!AccountHttp.requireSameOrigin(request, response)) {
            return;
        }
        var session = request.getSession(false);
        String id = AccountSessions.userId(session);
        if (id == null) {
            AccountHttp.error(response, 401, "Sign in to update your profile");
            return;
        }
        try {
            String name = PasswordAccounts.displayName(AccountHttp.field(AccountHttp.body(request), "name"));
            var updated = users.changeName(id, name);
            if (updated.isEmpty()) {
                AccountHttp.error(response, 404, "Profile not found");
                return;
            }
            session.setAttribute("USER_NAME", updated.get().getName());
            activity.logActivity(id, ActivityType.PROFILE_UPDATED, "Display name updated");
            AccountHttp.success(response, 200, "user", updated.get());
        } catch (IllegalArgumentException failure) {
            AccountHttp.error(response, 400, failure.getMessage());
        } catch (DatabaseException failure) {
            AccountHttp.error(response, 503, "Profile service is unavailable");
        }
    }
}
