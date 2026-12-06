package org.example.servlet;

import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.util.Map;
import java.util.Set;

@WebServlet("/api/*")
public class ControllerServlet extends HttpServlet {

    private static final String INTERNAL_DISPATCH_ATTRIBUTE =
            "internalDispatch";

    private record Route(
            String destination,
            Set<String> allowedMethods
    ) {}

    private static final Map<String, Route> ROUTES = Map.ofEntries(

            Map.entry(
                    "/auth/register",
                    new Route("/internal/auth/register", Set.of("POST"))
            ),
            Map.entry(
                    "/auth/login",
                    new Route("/internal/auth/login", Set.of("POST"))
            ),
            Map.entry(
                    "/auth/logout",
                    new Route("/internal/auth/logout", Set.of("POST"))
            ),

            Map.entry(
                    "/user/draft",
                    new Route("/internal/user/draft", Set.of("GET", "POST"))
            ),

            Map.entry(
                    "/admin/draft",
                    new Route("/internal/editor/draft", Set.of("GET", "POST"))
            ),

            Map.entry(
                    "/points",
                    new Route("/internal/area-check/points", Set.of("POST"))
            ),
            Map.entry(
                    "/points/check",
                    new Route("/internal/area-check/points/check", Set.of("POST"))
            ),
            Map.entry(
                    "/points/batch",
                    new Route("/internal/area-check/points/batch", Set.of("POST"))
            ),

            Map.entry(
                    "/admin/area",
                    new Route("/internal/admin/area",
                            Set.of("GET", "POST", "DELETE"))
            ),

            Map.entry(
                    "/history/version",
                    new Route("/internal/history/version", Set.of("POST"))
            ),
            Map.entry(
                    "/history/result",
                    new Route("/internal/history/result", Set.of("POST"))
            ),
            Map.entry(
                    "/history/time",
                    new Route("/internal/history/time", Set.of("POST"))
            )
    );

    @Override
    protected void service(
            HttpServletRequest request,
            HttpServletResponse response
    ) throws ServletException, IOException {

        String path = request.getPathInfo();

        if (path == null || path.isBlank() || "/".equals(path)) {
            response.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }

        Route route = ROUTES.get(path);

        if (route == null) {
            response.sendError(
                    HttpServletResponse.SC_NOT_FOUND,
                    "Unknown API endpoint: " + path
            );
            return;
        }

        String method = request.getMethod();

        if (!route.allowedMethods().contains(method)) {
            sendMethodNotAllowed(response, route.allowedMethods());
            return;
        }

        forward(request, response, route.destination());
    }

    private void forward(
            HttpServletRequest request,
            HttpServletResponse response,
            String destination
    ) throws ServletException, IOException {

        request.setAttribute(INTERNAL_DISPATCH_ATTRIBUTE, true);

        request.getRequestDispatcher(destination)
                .forward(request, response);
    }

    private void sendMethodNotAllowed(
            HttpServletResponse response,
            Set<String> allowedMethods
    ) throws IOException {

        response.setHeader(
                "Allow",
                String.join(", ", allowedMethods)
        );

        response.sendError(
                HttpServletResponse.SC_METHOD_NOT_ALLOWED
        );
    }
}