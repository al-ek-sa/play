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
        value = "/ws/history",
        configurator = HistoryWebSocketEndpoint.HttpSessionConfigurator.class
)
public class HistoryWebSocketEndpoint {

    private static final Logger LOGGER =
            Logger.getLogger(HistoryWebSocketEndpoint.class.getName());

    private static final String ALLOWED_ORIGINS_PROPERTY =
            "app.websocket.allowed-origins";
    private static final String HTTP_SESSION_KEY = "httpSession";
    private static final String USER_ID_ATTRIBUTE = "userId";
    private static final String SESSION_USER_ID_KEY = "webSocketUserId";

    @Inject
    private WebSocketSessionRegistry webSocketSessionRegistry;

    @Inject
    private UserRepository userRepository;

    @OnOpen
    public void onOpen(Session session, EndpointConfig endpointConfig) {
        HttpSession httpSession = resolveHttpSession(session, endpointConfig);
        if (httpSession == null) {
            closeSession(session, "HTTP session not found");
            return;
        }

        try {
            Object role = httpSession.getAttribute("role");
            if (!UserStatus.USER.equals(role)) {
                closeSession(session, "User account required");
                return;
            }

            UUID userId = parseUserId(httpSession.getAttribute(USER_ID_ATTRIBUTE));
            if (userId == null) {
                closeSession(session, "User is not authenticated");
                return;
            }

            var user = userRepository.findById(userId);
            if (user == null || !user.isEnabled()
                    || user.getRole() != UserStatus.USER) {
                closeSession(session, "User account is unavailable");
                return;
            }

            session.getUserProperties().put(SESSION_USER_ID_KEY, userId);
            webSocketSessionRegistry.register(userId, session);

            LOGGER.fine(() -> "User connected to history WebSocket: " + userId);
        } catch (IllegalStateException exception) {
            LOGGER.log(Level.WARNING, "HTTP session is no longer valid", exception);
            closeSession(session, "Session expired");
        } catch (RuntimeException exception) {
            LOGGER.log(Level.WARNING, "WebSocket authentication failed", exception);
            closeSession(session, "Authentication failed");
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
    }

    @OnError
    public void onError(Session session, Throwable error) {
        if (error != null) {
            LOGGER.log(Level.WARNING, "User history WebSocket error", error);
        }
        if (session != null) {
            unregister(session);
        }
    }

    private void unregister(Session session) {
        Object value = session.getUserProperties().remove(SESSION_USER_ID_KEY);
        if (value instanceof UUID userId) {
            webSocketSessionRegistry.unregister(userId, session);
        }
    }

    private void closeSession(Session session, String reason) {
        if (session == null || !session.isOpen()) {
            return;
        }
        try {
            session.close(new CloseReason(
                    CloseReason.CloseCodes.VIOLATED_POLICY, reason));
        } catch (Exception exception) {
            LOGGER.log(Level.FINE,
                    "Unable to close WebSocket connection: " + exception.getMessage(),
                    exception);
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