package org.example.servlet;

import jakarta.inject.Inject;
import jakarta.json.bind.Jsonb;
import jakarta.json.bind.JsonbBuilder;
import jakarta.json.bind.JsonbException;
import jakarta.persistence.OptimisticLockException;
import jakarta.persistence.PersistenceException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.example.dto.oldDto.DraftEditorDTO;
import org.example.entity.DraftEditorEntity;
import org.example.service.oldService.DraftEditorService;
import org.example.websocket.WebSocketSessionRegistry;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.logging.Level;
import java.util.logging.Logger;

@WebServlet("/internal/editor/draft")
public class DraftEditorServlet extends HttpServlet {

    private static final String SESSION_USER_ID = "userId";
    private static final Logger LOGGER = Logger.getLogger(DraftEditorServlet.class.getName());
    private final Jsonb jsonb = JsonbBuilder.create();

    @Inject
    private DraftEditorService draftService;

    @Inject
    private Validator validator;

    @Inject
    private WebSocketSessionRegistry webSocketSessionRegistry;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        configureResponse(response);
        UUID userId = authenticatedUserId(request, response);
        if (userId == null) return;

        try {
            Optional<DraftEditorEntity> optional = draftService.getDraft(userId);
            if (optional.isEmpty()) {
                sendError(response, 404, "DRAFT_NOT_FOUND", "Черновик не найден");
                return;
            }

            DraftEditorEntity draft = optional.get();
            jsonb.toJson(Map.of(
                    "success", true,
                    "offsetX", draft.getOffsetX(),
                    "offsetY", draft.getOffsetY(),
                    "rotation", draft.getRotation(),
                    "version", draft.getVersion()
            ), response.getWriter());
        } catch (SecurityException e) {
            sendError(response, 403, "FORBIDDEN", e.getMessage());
        } catch (IllegalArgumentException e) {
            sendError(response, 404, "USER_NOT_FOUND", e.getMessage());
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Failed to load editor draft for user " + userId, e);
            sendError(response, 500, "INTERNAL_ERROR", "Ошибка получения черновика");
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        configureResponse(response);
        UUID userId = authenticatedUserId(request, response);
        if (userId == null) return;

        DraftRequest body;
        try {
            body = jsonb.fromJson(request.getReader(), DraftRequest.class);
        } catch (JsonbException e) {
            sendError(response, 400, "INVALID_JSON", "Некорректный JSON");
            return;
        }

        if (body == null || body.offsetX == null || body.offsetY == null || body.rotation == null) {
            sendError(response, 400, "INVALID_DATA", "Необходимо заполнить все поля");
            return;
        }
        if (body.version != null && body.version < 0) {
            sendError(response, 400, "INVALID_VERSION", "Некорректная версия черновика");
            return;
        }

        DraftEditorDTO dto = new DraftEditorDTO(body.offsetX, body.offsetY, body.rotation);
        Set<ConstraintViolation<DraftEditorDTO>> violations = validator.validate(dto);
        if (!violations.isEmpty()) {
            sendError(response, 400, "VALIDATION_ERROR", violations.stream()
                    .map(ConstraintViolation::getMessage).collect(Collectors.joining("; ")));
            return;
        }

        try {
            draftService.saveOrUpdate(dto, userId, body.version);
            long currentVersion = draftService.getDraft(userId)
                    .orElseThrow(() -> new IllegalStateException("Черновик не найден после сохранения"))
                    .getVersion();

            Map<String, Object> notification = new java.util.HashMap<>();
            notification.put("type", "DRAFT_UPDATED");
            notification.put("version", currentVersion);
            if (body.clientId != null && !body.clientId.isBlank()
                    && body.clientId.length() <= 128) {
                notification.put("sourceTabId", body.clientId);
            }
            webSocketSessionRegistry.sendToUser(userId, jsonb.toJson(notification));

            response.setStatus(HttpServletResponse.SC_OK);
            jsonb.toJson(Map.of(
                    "success", true,
                    "version", currentVersion,
                    "message", "Черновик сохранён"
            ), response.getWriter());
        } catch (OptimisticLockException e) {
            sendError(response, 409, "DRAFT_VERSION_CONFLICT", e.getMessage());
        } catch (PersistenceException e) {
            sendError(response, 409, "DRAFT_VERSION_CONFLICT", "Черновик уже создан или изменён в другой вкладке");
        } catch (SecurityException e) {
            sendError(response, 403, "FORBIDDEN", e.getMessage());
        } catch (IllegalArgumentException e) {
            sendError(response, 400, "INVALID_DATA", e.getMessage());
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Failed to save editor draft for user " + userId, e);
            sendError(response, 500, "INTERNAL_ERROR", "Ошибка сохранения черновика");
        }
    }

    private UUID authenticatedUserId(HttpServletRequest request, HttpServletResponse response) throws IOException {
        var session = request.getSession(false);
        Object value = session == null ? null : session.getAttribute(SESSION_USER_ID);
        if (value == null) {
            sendError(response, 401, "UNAUTHORIZED", "Необходимо авторизоваться");
            return null;
        }
        try {
            return value instanceof UUID uuid ? uuid : UUID.fromString(value.toString());
        } catch (IllegalArgumentException e) {
            sendError(response, 401, "UNAUTHORIZED", "Некорректный идентификатор пользователя");
            return null;
        }
    }

    private void configureResponse(HttpServletResponse response) {
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
    }

    private void sendError(HttpServletResponse response, int status, String code, String message) throws IOException {
        response.setStatus(status);
        jsonb.toJson(Map.of(
                "success", false,
                "code", code,
                "message", message == null ? "Ошибка запроса" : message
        ), response.getWriter());
    }

    public static class DraftRequest {
        public BigDecimal offsetX;
        public BigDecimal offsetY;
        public BigDecimal rotation;
        public Long version;
        public String clientId;
    }
}