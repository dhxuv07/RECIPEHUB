package com.recipeapp.filter;

import com.recipeapp.auth.AccountSessions;
import com.recipeapp.exception.DatabaseException;
import com.recipeapp.model.User;
import com.recipeapp.repository.jdbc.JdbcUserRepository;
import com.recipeapp.repository.jdbc.MySqlDataSource;
import com.recipeapp.util.ServletJson;
import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.FilterConfig;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.util.Objects;

/**
 * Authentication Filter for protecting endpoints.
 * 
 * This filter ensures that only authenticated users can access protected resources.
 * 
 * Public endpoints (no authentication required):
 * - /
 * - /index.jsp
 * - /login.jsp
 * - /register.jsp
 * - /auth/* (except protected operations)
 * - /css/*
 * - /js/*
 * - /images/*
 * 
 * Protected endpoints (authentication required):
 * - /user/*
 * - /recipe/*
 * - /rating/*
 * - /comment/*
 * - /profile/*
 * - /admin/*
 * 
 * Behavior:
 * - If user is authenticated: continue to next filter/servlet
 * - If user is NOT authenticated: redirect to login page
 * - API requests: return 401 Unauthorized
 */
public class AuthenticationFilter implements Filter {
    private static final Logger logger = LoggerFactory.getLogger(AuthenticationFilter.class);
    
    private JdbcUserRepository users;

    // Public endpoints that do not require authentication
    private static final String[] PUBLIC_PATHS = {
        "/index.jsp",
        "/login.jsp",
        "/register.jsp",
        "/auth/logout",
        "/css/",
        "/js/",
        "/images/"
    };
    
    // Protected endpoints that require authentication
    private static final String[] PROTECTED_PATHS = {
        "/user/",
        "/recipe/",
        "/rating/",
        "/comment/",
        "/profile/",
        "/admin/"
    };

    @Override
    public void init(FilterConfig config) throws ServletException {
        users = new JdbcUserRepository(MySqlDataSource.fromEnvironment());
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain) 
            throws IOException, ServletException {
        
        if (!(request instanceof HttpServletRequest) || !(response instanceof HttpServletResponse)) {
            chain.doFilter(request, response);
            return;
        }
        
        HttpServletRequest httpRequest = (HttpServletRequest) request;
        HttpServletResponse httpResponse = (HttpServletResponse) response;
        
        String contextPath = httpRequest.getContextPath();
        String relativePath = httpRequest.getServletPath() + Objects.toString(httpRequest.getPathInfo(), "");

        // Check if this is a public path
        if (isPublicPath(relativePath)) {
            chain.doFilter(request, response);
            return;
        }
        
        // Check if this is a protected path
        if (isProtectedPath(relativePath)) {
            boolean authenticated;
            try {
                authenticated = refreshAccount(httpRequest);
            } catch (DatabaseException unavailable) {
                logger.error("Database failure while refreshing the authenticated account", unavailable);
                if (ServletJson.wantsJson(httpRequest)) {
                    ServletJson.error(httpResponse, HttpServletResponse.SC_SERVICE_UNAVAILABLE, "Account service is unavailable");
                } else {
                    httpResponse.sendError(HttpServletResponse.SC_SERVICE_UNAVAILABLE, "Account service is unavailable");
                }
                return;
            }
            if (!authenticated) {
                logger.debug("Unauthenticated access attempt to protected resource: {}", relativePath);
                
                if (ServletJson.wantsJson(httpRequest)) {
                    ServletJson.error(httpResponse, HttpServletResponse.SC_UNAUTHORIZED, "Unauthorized");
                } else {
                    // Browser request - redirect to login
                    httpResponse.sendRedirect(contextPath + "/login.jsp");
                }
                return;
            }
        }
        
        // Proceed with the request
        chain.doFilter(request, response);
    }

    private boolean refreshAccount(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        String id = AccountSessions.userId(session);
        if (id == null) {
            return false;
        }
        var user = users.findById(id).filter(User::isActive);
        if (user.isEmpty()) {
            session.invalidate();
            return false;
        }
        AccountSessions.populate(session, user.get());
        return true;
    }

    /**
     * Check if the requested path is public (no authentication required).
     */
    private boolean isPublicPath(String path) {
        // Exact matches
        if ("/".equals(path) || "/index.jsp".equals(path) || 
            "/login.jsp".equals(path) || "/register.jsp".equals(path) ||
            "/auth/logout".equals(path)) {
            return true;
        }
        
        // Prefix matches
        for (String publicPath : PUBLIC_PATHS) {
            if (publicPath.endsWith("/") && path.startsWith(publicPath)) {
                return true;
            }
        }
        
        return false;
    }

    /**
     * Check if the requested path is protected (authentication required).
     */
    private boolean isProtectedPath(String path) {
        if ("/admin".equals(path) || "/profile".equals(path) || "/profile.jsp".equals(path)
                || "/recipe".equals(path) || "/comment".equals(path) || "/rating".equals(path)) {
            return true;
        }
        for (String protectedPath : PROTECTED_PATHS) {
            if (path.startsWith(protectedPath)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void destroy() {
        logger.debug("AuthenticationFilter destroyed");
    }
}
