package org.example.websocket;

import jakarta.inject.Inject;
import jakarta.servlet.http.HttpSession;
import jakarta.websocket.CloseReason;
import jakarta.websocket.EndpointConfig;
import jakarta.websocket.OnClose;
import jakarta.websocket.OnError;
import jakarta.websocket.OnOpen;
import jakarta.websocket.Session;
import jakarta.websocket.server.HandshakeRequest;
import jakarta.websocket.server.ServerEndpoint;
import jakarta.websocket.server.ServerEndpointConfig;
import org.example.repository.oldRepository.UserRepository;
import org.example.status.UserStatus;

import java.util.Arrays;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

@ServerEndpoint(
        value = "/ws/admin/history",
        configurator = AdminHistoryWebSocketEndpoint.HttpSessionConfigurator.class
)
public class AdminHistoryWebSocketEndpoint {

    private static final Logger LOGGER =
            Logger.getLogger(AdminHistoryWebSocketEndpoint.class.getName());

    private static final String HTTP_SESSION_KEY = "httpSession";
    private static final String ADMIN_ID_KEY = "adminId";
    private static final String ALLOWED_ORIGINS_PROPERTY =
            "app.websocket.allowed-origins";

    @Inject
    private WebSocketSessionRegistry registry;

    @Inject
    private UserRepository userRepository;

    @OnOpen
    public void onOpen(Session session, EndpointConfig endpointConfig) {
        HttpSession httpSession = resolveHttpSession(session, endpointConfig);
        if (httpSession == null) {
            close(session, "Authentication required");
            return;
        }

        try {
            Object role = httpSession.getAttribute("role");
            if (!UserStatus.ADMIN.equals(role)) {
                close(session, "Administrator account required");
                return;
            }

            UUID adminId = parseUserId(httpSession.getAttribute("userId"));
            if (adminId == null) {
                close(session, "Invalid administrator session");
                return;
            }

            var admin = userRepository.findById(adminId);
            if (admin == null || !admin.isEnabled()
                    || admin.getRole() != UserStatus.ADMIN) {
                close(session, "Administrator account is unavailable");
                return;
            }

            session.getUserProperties().put(ADMIN_ID_KEY, adminId);
            registry.register(adminId, session);

            LOGGER.info(() ->
                    "Administrator connected to history WebSocket: " + adminId);

        } catch (IllegalStateException exception) {
            LOGGER.log(Level.WARNING, "HTTP session is no longer valid", exception);
            close(session, "Session expired");
        } catch (RuntimeException exception) {
            LOGGER.log(Level.WARNING, "WebSocket authentication failed", exception);
            close(session, "Authentication failed");
        }
    }

    private HttpSession resolveHttpSession(Session session, EndpointConfig endpointConfig) {
        Object value = endpointConfig.getUserProperties().get(HTTP_SESSION_KEY);
        if (!(value instanceof HttpSession)) {
            value = session.getUserProperties().get(HTTP_SESSION_KEY);
        }
        if (value instanceof HttpSession httpSession) {
            session.getUserProperties().put(HTTP_SESSION_KEY, httpSession);
            return httpSession;
        }
        LOGGER.warning("WebSocket connection has no associated HTTP session");
        return null;
    }

    private UUID parseUserId(Object value) {
        if (value instanceof UUID uuid) {
            return uuid;
        }
        if (value instanceof String text && !text.isBlank()) {
            try {
                return UUID.fromString(text);
            } catch (IllegalArgumentException ignored) {
                return null;
            }
        }
        return null;
    }

    @OnClose
    public void onClose(Session session, CloseReason reason) {
        unregister(session);
        LOGGER.fine(() ->
                "Administrator history WebSocket closed: " + reason.getReasonPhrase());
    }

    @OnError
    public void onError(Session session, Throwable error) {
        if (error != null) {
            LOGGER.log(Level.WARNING, "Administrator history WebSocket error", error);
        }
        if (session != null) {
            unregister(session);
        }
    }

    private void unregister(Session session) {
        Object value = session.getUserProperties().remove(ADMIN_ID_KEY);
        if (value instanceof UUID adminId) {
            registry.unregister(adminId, session);
        }
    }

    private void close(Session session, String reason) {
        if (session == null || !session.isOpen()) {
            return;
        }
        try {
            session.close(new CloseReason(
                    CloseReason.CloseCodes.VIOLATED_POLICY, reason));
        } catch (Exception exception) {
            LOGGER.log(Level.FINE, "Unable to close WebSocket connection", exception);
        }
    }

    public static class HttpSessionConfigurator
            extends ServerEndpointConfig.Configurator {

        @Override
        public boolean checkOrigin(String origin) {
            if (origin == null || origin.isBlank()) {
                return false;
            }

            String configured = System.getProperty(ALLOWED_ORIGINS_PROPERTY, "");
            if (configured.isBlank()) {
                LOGGER.warning("WebSocket rejected: allowed origins are not configured");
                return false;
            }

            return Arrays.stream(configured.split(","))
                    .map(String::trim)
                    .filter(value -> !value.isEmpty())
                    .anyMatch(origin::equals);
        }

        @Override
        public void modifyHandshake(
                ServerEndpointConfig config,
                HandshakeRequest request,
                jakarta.websocket.HandshakeResponse response) {
            HttpSession httpSession = (HttpSession) request.getHttpSession();
            if (httpSession == null) {
                LOGGER.warning("WebSocket handshake has no HTTP session");
                return;
            }
            config.getUserProperties().put(HTTP_SESSION_KEY, httpSession);
        }
    }
}