package org.example.servlet;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.inject.Inject;
import jakarta.persistence.PersistenceException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.example.entity.AreaVersionEntity;
import org.example.service.oldService.AdminService;
import org.example.service.oldService.HistoryAreaService;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@WebServlet("/internal/admin/history")
public class AdminHistoryServlet extends HttpServlet {

    private static final ObjectMapper JSON = new ObjectMapper();

    @Inject
    private HistoryAreaService historyService;

    @Inject
    private AdminService adminService;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        configureResponse(response);
        UUID userId = authenticatedUserId(request, response);
        if (userId == null) return;

        try {
            List<Map<String, Object>> records = historyService.findAllByUser(userId)
                    .stream()
                    .map(this::toResponse)
                    .toList();
            JSON.writeValue(response.getWriter(), records);
        } catch (SecurityException e) {
            sendError(response, 403, "FORBIDDEN", e.getMessage());
        } catch (IllegalArgumentException e) {
            sendError(response, 404, "USER_NOT_FOUND", e.getMessage());
        } catch (Exception e) {
            sendError(response, 500, "INTERNAL_ERROR", "Не удалось загрузить историю редактора");
        }
    }

    @Override
    protected void doDelete(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        configureResponse(response);
        UUID userId = authenticatedUserId(request, response);
        if (userId == null) return;

        try {
            String rawVersion = request.getParameter("version");
            if (rawVersion == null) {
                sendError(response, 400, "VERSION_REQUIRED", "Не указан номер версии");
                return;
            }
            int version = Integer.parseInt(rawVersion);
            if (version < 1) throw new NumberFormatException();
            adminService.deleteArea(version, userId);
            JSON.writeValue(response.getWriter(), Map.of("success", true));
        } catch (NumberFormatException e) {
            sendError(response, 400, "INVALID_VERSION", "Некорректный номер версии");
        } catch (SecurityException e) {
            sendError(response, 403, "FORBIDDEN", e.getMessage());
        } catch (IllegalArgumentException e) {
            sendError(response, 404, "NOT_FOUND", e.getMessage());
        } catch (PersistenceException e) {
            sendError(response, 409, "AREA_IN_USE", "Версия используется в истории проверок и не может быть удалена");
        } catch (Exception e) {
            sendError(response, 500, "INTERNAL_ERROR", "Не удалось удалить версию области");
        }
    }

    private Map<String, Object> toResponse(AreaVersionEntity area) {
        return Map.of(
                "id", area.getId().toString(),
                "version", area.getVersion(),
                "offsetX", area.getOffsetX(),
                "offsetY", area.getOffsetY(),
                "rotation", area.getRotation(),
                "active", area.isActive(),
                "createdAt", area.getCreatedAt().toString()
        );
    }

    private UUID authenticatedUserId(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        var session = request.getSession(false);
        Object value = session == null ? null : session.getAttribute("userId");
        if (value == null) {
            sendError(response, 401, "UNAUTHORIZED", "Необходимо авторизоваться");
            return null;
        }
        try {
            return value instanceof UUID uuid ? uuid : UUID.fromString(value.toString());
        } catch (IllegalArgumentException e) {
            sendError(response, 401, "UNAUTHORIZED", "Некорректная сессия пользователя");
            return null;
        }
    }

    private void configureResponse(HttpServletResponse response) {
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
    }

    private void sendError(HttpServletResponse response, int status, String code, String message)
            throws IOException {
        response.setStatus(status);
        JSON.writeValue(response.getWriter(), Map.of(
                "success", false,
                "code", code,
                "message", message == null ? "Ошибка запроса" : message
        ));
    }
}
