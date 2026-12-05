package org.example.servlet;

import jakarta.inject.Inject;
import jakarta.json.bind.Jsonb;
import jakarta.json.bind.JsonbBuilder;
import jakarta.json.bind.JsonbException;
import jakarta.persistence.OptimisticLockException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;

import org.example.dto.DraftEditorDTO;
import org.example.entity.DraftEditorEntity;
import org.example.service.DraftEditorService;

import java.io.IOException;
import java.math.BigDecimal;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@WebServlet("/internal/editor/draft")
public class DraftEditorServlet extends HttpServlet {

    private static final String SESSION_USER_ID = "userId";

    private final Jsonb jsonb = JsonbBuilder.create();

    @Inject
    private DraftEditorService draftService;

    @Inject
    private Validator validator;

    /**
     * Получение черновика редактора
     */
    @Override
    protected void doGet(
            HttpServletRequest request,
            HttpServletResponse response
    ) throws IOException {

        configureResponse(response);

        try {
            UUID userId = getUserId(request);

            Optional<DraftEditorEntity> optionalDraft =
                    draftService.getDraft(userId);

            if (optionalDraft.isEmpty()) {
                sendError(
                        response,
                        HttpServletResponse.SC_NOT_FOUND,
                        "DRAFT_NOT_FOUND",
                        "Черновик не найден"
                );
                return;
            }

            DraftEditorEntity draft = optionalDraft.get();

            response.setStatus(HttpServletResponse.SC_OK);

            jsonb.toJson(
                    Map.of(
                            "success", true,
                            "offsetX", draft.getOffsetX(),
                            "offsetY", draft.getOffsetY(),
                            "rotation", draft.getRotation(),
                            "version", draft.getVersion()
                    ),
                    response.getWriter()
            );

        } catch (SecurityException e) {
            sendError(
                    response,
                    HttpServletResponse.SC_FORBIDDEN,
                    "FORBIDDEN",
                    e.getMessage()
            );

        } catch (IllegalArgumentException e) {
            sendError(
                    response,
                    HttpServletResponse.SC_UNAUTHORIZED,
                    "UNAUTHORIZED",
                    e.getMessage()
            );

        } catch (Exception e) {
            sendError(
                    response,
                    HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "INTERNAL_ERROR",
                    "Ошибка получения черновика"
            );
        }
    }

    /**
     * Создание или обновление черновика редактора
     */
    @Override
    protected void doPost(
            HttpServletRequest request,
            HttpServletResponse response
    ) throws IOException {

        configureResponse(response);

        try {
            UUID userId = getUserId(request);

            DraftRequest draftRequest;

            try {
                draftRequest = jsonb.fromJson(
                        request.getReader(),
                        DraftRequest.class
                );
            } catch (JsonbException e) {
                sendError(
                        response,
                        HttpServletResponse.SC_BAD_REQUEST,
                        "INVALID_JSON",
                        "Некорректный JSON"
                );
                return;
            }

            if (draftRequest == null
                    || draftRequest.offsetX == null
                    || draftRequest.offsetY == null
                    || draftRequest.rotation == null) {

                sendError(
                        response,
                        HttpServletResponse.SC_BAD_REQUEST,
                        "INVALID_DATA",
                        "Необходимо заполнить все поля"
                );
                return;
            }

            DraftEditorDTO draftDTO = new DraftEditorDTO(
                    draftRequest.offsetX,
                    draftRequest.offsetY,
                    draftRequest.rotation,
                    draftRequest.version
            );

            Set<ConstraintViolation<DraftEditorDTO>> violations =
                    validator.validate(draftDTO);

            if (!violations.isEmpty()) {
                String message = violations.stream()
                        .map(ConstraintViolation::getMessage)
                        .collect(Collectors.joining("; "));

                sendError(
                        response,
                        HttpServletResponse.SC_BAD_REQUEST,
                        "VALIDATION_ERROR",
                        message
                );
                return;
            }

            long version = draftService.saveOrUpdate(
                    draftDTO,
                    userId,
                    draftRequest.version
            );

            response.setStatus(HttpServletResponse.SC_OK);

            jsonb.toJson(
                    Map.of(
                            "success", true,
                            "version", version,
                            "message", "Черновик успешно сохранён"
                    ),
                    response.getWriter()
            );

        } catch (OptimisticLockException e) {
            sendError(
                    response,
                    HttpServletResponse.SC_CONFLICT,
                    "DRAFT_VERSION_CONFLICT",
                    e.getMessage()
            );

        } catch (SecurityException e) {
            sendError(
                    response,
                    HttpServletResponse.SC_FORBIDDEN,
                    "FORBIDDEN",
                    e.getMessage()
            );

        } catch (IllegalArgumentException e) {
            sendError(
                    response,
                    HttpServletResponse.SC_UNAUTHORIZED,
                    "UNAUTHORIZED",
                    e.getMessage()
            );

        } catch (Exception e) {
            sendError(
                    response,
                    HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "INTERNAL_ERROR",
                    "Ошибка сохранения черновика"
            );
        }
    }

    /**
     * Получение идентификатора пользователя из HTTP-сессии
     */
    private UUID getUserId(HttpServletRequest request) {

        var session = request.getSession(false);

        if (session == null) {
            throw new IllegalArgumentException(
                    "Необходима авторизация"
            );
        }

        Object userId = session.getAttribute(SESSION_USER_ID);

        if (userId == null) {
            throw new IllegalArgumentException(
                    "Пользователь не авторизован"
            );
        }

        if (userId instanceof UUID uuid) {
            return uuid;
        }

        try {
            return UUID.fromString(userId.toString());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(
                    "Некорректный идентификатор пользователя"
            );
        }
    }

    private void configureResponse(
            HttpServletResponse response
    ) {
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
    }

    private void sendError(
            HttpServletResponse response,
            int status,
            String code,
            String message
    ) throws IOException {

        response.setStatus(status);

        jsonb.toJson(
                Map.of(
                        "success", false,
                        "code", code,
                        "message", message
                ),
                response.getWriter()
        );
    }

    /**
     * Данные запроса на создание или обновление черновика
     */
    public static class DraftRequest {

        public BigDecimal offsetX;

        public BigDecimal offsetY;

        public BigDecimal rotation;

        public Long version;
    }
}
