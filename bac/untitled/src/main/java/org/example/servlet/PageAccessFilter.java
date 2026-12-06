package org.example.servlet;

import jakarta.servlet.Filter;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletRequest;
import jakarta.servlet.ServletResponse;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.example.status.UserStatus;

import java.io.IOException;
import java.util.Set;

@WebFilter(urlPatterns = {
        "/login.xhtml", "/register.xhtml", "/user.xhtml", "/auth.xhtml"
})
public class PageAccessFilter implements Filter {

    private static final Set<String> AUTH_PAGES =
            Set.of("/login.xhtml", "/register.xhtml");

    @Override
    public void doFilter(ServletRequest request, ServletResponse response,
                         FilterChain chain) throws IOException, ServletException {
        HttpServletRequest httpRequest = (HttpServletRequest) request;
        HttpServletResponse httpResponse = (HttpServletResponse) response;

        httpResponse.setHeader("Cache-Control", "no-store, no-cache, must-revalidate, max-age=0");
        httpResponse.setHeader("Pragma", "no-cache");
        httpResponse.setDateHeader("Expires", 0);

        var session = httpRequest.getSession(false);
        Object role = session == null ? null : session.getAttribute("role");
        String path = httpRequest.getServletPath();
        String context = httpRequest.getContextPath();

        if (role == null) {
            if ("/user.xhtml".equals(path) || "/auth.xhtml".equals(path)) {
                httpResponse.sendRedirect(context + "/login.xhtml");
                return;
            }
            chain.doFilter(request, response);
            return;
        }

        if (AUTH_PAGES.contains(path)) {
            redirectToRoleHome(httpResponse, context, role);
            return;
        }

        if ("/user.xhtml".equals(path) && !UserStatus.USER.equals(role)) {
            httpResponse.sendRedirect(context + "/auth.xhtml");
            return;
        }

        if ("/auth.xhtml".equals(path) && !UserStatus.ADMIN.equals(role)) {
            httpResponse.sendRedirect(context + "/user.xhtml");
            return;
        }

        chain.doFilter(request, response);
    }

    private void redirectToRoleHome(HttpServletResponse response,
                                    String context, Object role) throws IOException {
        if (UserStatus.ADMIN.equals(role)) {
            response.sendRedirect(context + "/auth.xhtml");
        } else if (UserStatus.USER.equals(role)) {
            response.sendRedirect(context + "/user.xhtml");
        } else {
            response.sendRedirect(context + "/login.xhtml");
        }
    }
}