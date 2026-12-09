package com.recipeapp.servlet;

import com.recipeapp.auth.AccountSessions;
import com.recipeapp.auth.PasswordAccounts;
import com.recipeapp.auth.PasswordAccounts.DuplicateEmailException;
import com.recipeapp.exception.DatabaseException;
import com.recipeapp.model.User;
import com.recipeapp.repository.jdbc.JdbcAccountRepository;
import com.recipeapp.repository.jdbc.MySqlDataSource;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.Arrays;

@WebServlet(urlPatterns = {"/auth/register", "/auth/login"})
public class AuthSessionServlet extends HttpServlet {
    private static final Logger logger = LoggerFactory.getLogger(AuthSessionServlet.class);
    private PasswordAccounts accounts;

    @Override
    public void init() {
        accounts = new PasswordAccounts(new JdbcAccountRepository(MySqlDataSource.fromEnvironment()));
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        if (!AccountHttp.requireSameOrigin(request, response)) {
            return;
        }
        boolean registering = "/auth/register".equals(request.getServletPath());
        char[] password = null;
        try {
            var body = AccountHttp.body(request);
            String email = AccountHttp.field(body, "email");
            password = AccountHttp.field(body, "password").toCharArray();
            User user = registering
                    ? accounts.register(AccountHttp.field(body, "name"), email, password)
                    : accounts.signIn(email, password).orElse(null);
            if (user == null) {
                AccountHttp.error(response, HttpServletResponse.SC_UNAUTHORIZED, "Email or password is incorrect");
                return;
            }
            var session = AccountSessions.signIn(request, user);
            AccountHttp.success(response, registering ? HttpServletResponse.SC_CREATED : HttpServletResponse.SC_OK,
                    "redirect", AccountSessions.dashboardPath(session));
        } catch (DuplicateEmailException failure) {
            AccountHttp.error(response, HttpServletResponse.SC_CONFLICT, failure.getMessage());
        } catch (IllegalArgumentException failure) {
            AccountHttp.error(response, HttpServletResponse.SC_BAD_REQUEST, failure.getMessage());
        } catch (DatabaseException | IllegalStateException failure) {
            logger.error("MySQL account request could not be completed");
            AccountHttp.error(response, HttpServletResponse.SC_SERVICE_UNAVAILABLE, "Account service is unavailable");
        } finally {
            if (password != null) {
                Arrays.fill(password, '\0');
            }
        }
    }
}
