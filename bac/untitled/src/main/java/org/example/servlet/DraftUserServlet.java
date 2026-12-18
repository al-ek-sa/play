package org.example.servlet;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.inject.Inject;
import jakarta.persistence.OptimisticLockException;
import jakarta.persistence.PersistenceException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.example.dto.oldDto.DraftUserDTO;
import org.example.entity.DraftUserEntity;
import org.example.service.oldService.DraftUserService;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@WebServlet("/internal/user/draft")
public class DraftUserServlet extends HttpServlet {

    private static final ObjectMapper JSON = new ObjectMapper();

    @Inject
    private DraftUserService draftService;

    @Inject
    private Validator validator;

    @Override
    protected void doGet(HttpServletRequest request, HttpServletResponse response) throws IOException {
        configureResponse(response);
        UUID userId = authenticatedUserId(request, response);
        if (userId == null) return;

        try {
            Optional<DraftUserEntity> optional = draftService.getDraft(userId);
            if (optional.isEmpty()) {
                sendError(response, 404, "DRAFT_NOT_FOUND", "Черновик не найден");
                return;
            }

            DraftUserEntity draft = optional.get();
            JSON.writeValue(response.getWriter(), Map.of(
                    "x", draft.getX(),
                    "y", draft.getY(),
                    "r", draft.getR(),
                    "version", draft.getVersion()
            ));
        } catch (SecurityException e) {
            sendError(response, 403, "FORBIDDEN", e.getMessage());
        } catch (IllegalArgumentException e) {
            sendError(response, 404, "USER_NOT_FOUND", e.getMessage());
        } catch (Exception e) {
            sendError(response, 500, "INTERNAL_ERROR", "Не удалось получить черновик");
        }
    }

    @Override
    protected void doPost(HttpServletRequest request, HttpServletResponse response) throws IOException {
        configureResponse(response);
        UUID userId = authenticatedUserId(request, response);
        if (userId == null) return;

        DraftRequest body;
        try {
            body = JSON.readValue(request.getReader(), DraftRequest.class);
        } catch (Exception e) {
            sendError(response, 400, "INVALID_JSON", "Некорректный JSON");
            return;
        }

        if (body == null) {
            sendError(response, 400, "INVALID_DATA", "Тело запроса обязательно");
            return;
        }

        DraftUserDTO dto = new DraftUserDTO(body.x, body.y, body.r);
        Set<ConstraintViolation<DraftUserDTO>> violations = validator.validate(dto);
        if (!violations.isEmpty()) {
            sendError(response, 400, "VALIDATION_ERROR", violations.stream()
                    .map(ConstraintViolation::getMessage).findFirst().orElse("Ошибка валидации"));
            return;
        }

        if (body.version != null && body.version < 0) {
            sendError(response, 400, "INVALID_VERSION", "Некорректная версия черновика");
            return;
        }

        try {
            long version = draftService.saveOrUpdate(dto, userId, body.version);
            JSON.writeValue(response.getWriter(), Map.of(
                    "success", true,
                    "version", version,
                    "message", "Черновик сохранён"
            ));
        } catch (OptimisticLockException e) {
            sendError(response, 409, "DRAFT_VERSION_CONFLICT", e.getMessage());
        } catch (PersistenceException e) {
            sendError(response, 409, "DRAFT_VERSION_CONFLICT", "Черновик уже создан или изменён в другой вкладке");
        } catch (SecurityException e) {
            sendError(response, 403, "FORBIDDEN", e.getMessage());
        } catch (IllegalArgumentException e) {
            sendError(response, 400, "INVALID_DATA", e.getMessage());
        } catch (Exception e) {
            sendError(response, 500, "INTERNAL_ERROR", "Не удалось сохранить черновик");
        }
    }

    private UUID authenticatedUserId(HttpServletRequest request, HttpServletResponse response) throws IOException {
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

    private void sendError(HttpServletResponse response, int status, String code, String message) throws IOException {
        response.setStatus(status);
        JSON.writeValue(response.getWriter(), Map.of(
                "success", false,
                "code", code,
                "message", message == null ? "Ошибка запроса" : message
        ));
    }

    public static class DraftRequest {
        public BigDecimal x;
        public BigDecimal y;
        public BigDecimal r;
        public Long version;
    }
}
