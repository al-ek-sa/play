package org.example.servlet;

import jakarta.servlet.*;
import jakarta.servlet.annotation.WebFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;

import java.io.IOException;
import java.security.SecureRandom;
import java.util.Base64;

@WebFilter(
        urlPatterns = {"/api/*", "*.xhtml", "/lab4/*"},
        dispatcherTypes = {DispatcherType.REQUEST}
)
public class CsrfProtectionFilter implements Filter {

    public static final String SESSION_ATTRIBUTE = "csrfToken";
    public static final String REQUEST_ATTRIBUTE = "csrfToken";
    public static final String HEADER_NAME = "X-CSRF-Token";
    public static final String PARAMETER_NAME = "_csrf";

    private static final SecureRandom RANDOM = new SecureRandom();

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest httpRequest = (HttpServletRequest) request;
        HttpServletResponse httpResponse = (HttpServletResponse) response;
        httpResponse.setHeader("Cache-Control", "no-store");
        httpResponse.setHeader("X-Content-Type-Options", "nosniff");
        httpResponse.setHeader("X-Frame-Options", "SAMEORIGIN");
        httpResponse.setHeader("Referrer-Policy", "strict-origin-when-cross-origin");

        HttpSession session = httpRequest.getSession(true);

        String token = session == null ? null : (String) session.getAttribute(SESSION_ATTRIBUTE);
        if (session != null && (token == null || token.isBlank())) {
            token = newToken();
            session.setAttribute(SESSION_ATTRIBUTE, token);
        }
        if (token != null) {
            httpRequest.setAttribute(REQUEST_ATTRIBUTE, token);
        }

        String method = httpRequest.getMethod();
        boolean stateChanging = !("GET".equalsIgnoreCase(method)
                || "HEAD".equalsIgnoreCase(method)
                || "OPTIONS".equalsIgnoreCase(method)
                || "TRACE".equalsIgnoreCase(method));

        if (stateChanging) {
            String supplied = httpRequest.getHeader(HEADER_NAME);
            if (supplied == null || supplied.isBlank()) {
                supplied = httpRequest.getParameter(PARAMETER_NAME);
            }
            if (token == null || supplied == null || !constantTimeEquals(token, supplied)) {
                httpResponse.sendError(HttpServletResponse.SC_FORBIDDEN, "CSRF token is missing or invalid");
                return;
            }
        }

        chain.doFilter(request, response);
    }

    private static String newToken() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static boolean constantTimeEquals(String expected, String actual) {
        if (expected == null || actual == null) return false;
        return java.security.MessageDigest.isEqual(
                expected.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                actual.getBytes(java.nio.charset.StandardCharsets.UTF_8)
        );
    }
}
