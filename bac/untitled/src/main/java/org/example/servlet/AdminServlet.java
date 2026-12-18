package org.example.servlet;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.inject.Inject;
import jakarta.persistence.PersistenceException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.example.dto.oldDto.AreaDTO;
import org.example.entity.AreaVersionEntity;
import org.example.service.oldService.AdminService;

import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

@WebServlet("/internal/admin/area")
public class AdminServlet extends HttpServlet {

    private static final ObjectMapper JSON = new ObjectMapper();
    private static final Logger LOGGER = Logger.getLogger(AdminServlet.class.getName());

    @Inject
    private AdminService adminService;

    @Inject
    private Validator validator;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        configureResponse(response);
        UUID userId = authenticatedUserId(request, response);
        if (userId == null) return;

        try {
            AreaVersionEntity area = adminService.getCurrentArea(userId);
            if (area == null) {
                sendError(response, 404, "ACTIVE_AREA_NOT_FOUND", "Активная область ещё не создана");
                return;
            }

            response.setStatus(HttpServletResponse.SC_OK);
            JSON.writeValue(response.getWriter(), Map.of(
                    "id", area.getId().toString(),
                    "version", area.getVersion(),
                    "offsetX", area.getOffsetX(),
                    "offsetY", area.getOffsetY(),
                    "rotation", area.getRotation(),
                    "createdAt", area.getCreatedAt().toString()
            ));
        } catch (SecurityException e) {
            sendError(response, 403, "FORBIDDEN", e.getMessage());
        } catch (IllegalArgumentException e) {
            sendError(response, 404, "USER_NOT_FOUND", e.getMessage());
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Failed to load the active editor area", e);
            sendError(response, 500, "INTERNAL_ERROR", "Не удалось получить активную область");
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        configureResponse(response);
        UUID userId = authenticatedUserId(request, response);
        if (userId == null) return;

        AreaDTO dto;
        try {
            dto = JSON.readValue(request.getReader(), AreaDTO.class);
        } catch (Exception e) {
            sendError(response, 400, "INVALID_JSON", "Некорректный JSON");
            return;
        }

        if (dto == null) {
            sendError(response, 400, "INVALID_DATA", "Тело запроса обязательно");
            return;
        }

        Set<ConstraintViolation<AreaDTO>> violations = validator.validate(dto);
        if (!violations.isEmpty()) {
            sendError(response, 400, "VALIDATION_ERROR", violations.stream()
                    .map(ConstraintViolation::getMessage)
                    .findFirst().orElse("Ошибка валидации"));
            return;
        }

        try {
            int version = adminService.saveArea(dto, userId);
            response.setStatus(HttpServletResponse.SC_CREATED);
            JSON.writeValue(response.getWriter(), Map.of(
                    "success", true,
                    "version", version,
                    "message", "Область опубликована"
            ));
        } catch (SecurityException e) {
            sendError(response, 403, "FORBIDDEN", e.getMessage());
        } catch (IllegalArgumentException e) {
            sendError(response, 400, "INVALID_DATA", e.getMessage());
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Failed to publish the editor area", e);
            sendError(response, 500, "INTERNAL_ERROR", "Не удалось сохранить область");
        }
    }

    @Override
    protected void doDelete(HttpServletRequest request, HttpServletResponse response)
            throws IOException {
        configureResponse(response);
        UUID userId = authenticatedUserId(request, response);
        if (userId == null) return;

        String value = request.getParameter("version");
        if (value == null || value.isBlank()) {
            sendError(response, 400, "VERSION_REQUIRED", "Укажите номер версии для удаления");
            return;
        }

        try {
            int version = Integer.parseInt(value);
            if (version < 1) throw new NumberFormatException();
            adminService.deleteArea(version, userId);
            JSON.writeValue(response.getWriter(), Map.of("success", true, "message", "Версия удалена"));
        } catch (NumberFormatException e) {
            sendError(response, 400, "INVALID_VERSION", "Некорректный номер версии");
        } catch (SecurityException e) {
            sendError(response, 403, "FORBIDDEN", e.getMessage());
        } catch (IllegalArgumentException e) {
            sendError(response, 404, "NOT_FOUND", e.getMessage());
        } catch (PersistenceException e) {
            sendError(response, 409, "AREA_IN_USE", "Версия используется в истории проверок и не может быть удалена");
        } catch (Exception e) {
            LOGGER.log(Level.SEVERE, "Failed to delete editor area version", e);
            sendError(response, 500, "INTERNAL_ERROR", "Не удалось удалить версию области");
        }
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