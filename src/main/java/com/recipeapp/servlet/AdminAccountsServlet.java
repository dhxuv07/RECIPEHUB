package com.recipeapp.servlet;

import com.recipeapp.auth.AccountSessions;
import com.recipeapp.exception.DatabaseException;
import com.recipeapp.model.ActivityType;
import com.recipeapp.model.Role;
import com.recipeapp.model.User;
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
import java.util.Optional;

@WebServlet("/admin/api/users/*")
public class AdminAccountsServlet extends HttpServlet {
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
        try {
            String path = request.getPathInfo();
            if (path == null || "/".equals(path)) {
                AccountHttp.success(response, 200, "users", users.findAll());
            } else if ("/count".equals(path)) {
                AccountHttp.success(response, 200, "totalUsers", users.count());
            } else {
                AccountHttp.error(response, 404, "Account route not found");
            }
        } catch (DatabaseException failure) {
            AccountHttp.error(response, 503, "Account service is unavailable");
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        if (!AccountHttp.requireSameOrigin(request, response)) {
            return;
        }
        String path = request.getPathInfo();
        String[] parts = path == null ? new String[0] : path.split("/", -1);
        if (parts.length != 3 || parts[1].isBlank() || parts[1].length() > 255) {
            AccountHttp.error(response, 404, "Account route not found");
            return;
        }

        String target = parts[1];
        String actor = AccountSessions.userId(request.getSession(false));
        try {
            Optional<User> updated;
            ActivityType event;
            switch (parts[2]) {
                case "promote" -> {
                    updated = users.changeRole(target, Role.ADMIN);
                    event = ActivityType.USER_ROLE_UPDATED;
                }
                case "activate" -> {
                    updated = users.changeActive(target, true);
                    event = ActivityType.USER_ACTIVATED;
                }
                case "deactivate" -> {
                    if (target.equals(actor)) {
                        AccountHttp.error(response, 400, "Use another administrator to deactivate this account");
                        return;
                    }
                    updated = users.changeActive(target, false);
                    event = ActivityType.USER_DEACTIVATED;
                }
                default -> {
                    AccountHttp.error(response, 404, "Account route not found");
                    return;
                }
            }
            if (updated.isEmpty()) {
                AccountHttp.error(response, 404, "Account not found");
                return;
            }
            activity.logActivity(actor, event, "Target account " + target);
            AccountHttp.success(response, 200, "user", updated.get());
        } catch (DatabaseException failure) {
            AccountHttp.error(response, 503, "Account service is unavailable");
        }
    }
}
