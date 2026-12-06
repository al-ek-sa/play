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

@WebFilter(urlPatterns = {"/user.xhtml", "/auth.xhtml"})
public class PageAccessFilter implements Filter {

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest httpRequest = (HttpServletRequest) request;
        HttpServletResponse httpResponse = (HttpServletResponse) response;

        var session = httpRequest.getSession(false);
        Object role = session == null ? null : session.getAttribute("role");
        String path = httpRequest.getServletPath();

        if (role == null) {
            httpResponse.sendRedirect(httpRequest.getContextPath() + "/login.xhtml");
            return;
        }

        if ("/user.xhtml".equals(path) && !UserStatus.USER.equals(role)) {
            httpResponse.sendRedirect(httpRequest.getContextPath() + "/auth.xhtml");
            return;
        }

        if ("/auth.xhtml".equals(path) && !UserStatus.ADMIN.equals(role)) {
            httpResponse.sendRedirect(httpRequest.getContextPath() + "/user.xhtml");
            return;
        }

        chain.doFilter(request, response);
    }
}
