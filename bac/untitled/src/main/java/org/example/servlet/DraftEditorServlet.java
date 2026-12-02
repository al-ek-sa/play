package org.example.servlet;

import jakarta.inject.Inject;
import jakarta.json.bind.Jsonb;
import jakarta.json.bind.JsonbBuilder;
import jakarta.servlet.ServletException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import jakarta.persistence.OptimisticLockException;

import org.example.dto.DraftEditorDTO;
import org.example.entity.DraftAuthorEntity;
import org.example.service.DraftEditorService;

import java.io.IOException;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@WebServlet("/internal/draft/*")
public class DraftEditorServlet extends HttpServlet {

    @Inject
    private DraftEditorService draftService;

    @Inject
    private Validator validator;

    private final Jsonb jsonb = JsonbBuilder.create();

    private static final String SESSION_USER_ID = "userId";

    @Override
    protected void doGet(
            HttpServletRequest request,
            HttpServletResponse response
    ) throws ServletException, IOException {

        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        try {
            UUID userId = getUserId(request);

            DraftAuthorEntity draft = draftService.getDraft(userId)
                    .orElse(null);

            if (draft == null) {
                sendError(
                        response,
                        HttpServletResponse.SC_NOT_FOUND,
                        "DRAFT_NOT_FOUND",
                        "Черновик не найден"
                );
                return;
            }

            response.setStatus(HttpServletResponse.SC_OK);

            response.getWriter().write(jsonb.toJson(
                    Map.of(
                            "success", true,
                            "offsetX", draft.getOffsetX(),
                            "offsetY", draft.getOffsetY(),
                            "rotation", draft.getRotation(),
                            "version", draft.getVersion()
                    )
            ));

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

    @Override
    protected void doPost(
            HttpServletRequest request,
            HttpServletResponse response
    ) throws ServletException, IOException {

        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");

        try {
            UUID userId = getUserId(request);

            DraftRequest draftRequest = jsonb.fromJson(
                    request.getReader(),
                    DraftRequest.class
            );

            if (draftRequest == null ||
                    draftRequest.offsetX == null ||
                    draftRequest.offsetY == null ||
                    draftRequest.rotation == null) {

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

            response.getWriter().write(jsonb.toJson(
                    Map.of(
                            "success", true,
                            "version", version,
                            "message", "Черновик сохранён"
                    )
            ));

        } catch (OptimisticLockException e) {
            sendError(
                    response,
                    HttpServletResponse.SC_CONFLICT,
                    "DRAFT_VERSION_CONFLICT",
                    "Черновик был изменён в другой вкладке. " +
                            "Ваши изменения не сохранены."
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

    private UUID getUserId(HttpServletRequest request) {
        if (request.getSession(false) == null) {
            throw new IllegalArgumentException(
                    "Необходима авторизация"
            );
        }

        Object userId = request.getSession(false)
                .getAttribute(SESSION_USER_ID);

        if (userId == null) {
            throw new IllegalArgumentException(
                    "Пользователь не авторизован"
            );
        }

        if (userId instanceof UUID uuid) {
            return uuid;
        }

        return UUID.fromString(userId.toString());
    }

    private void sendError(
            HttpServletResponse response,
            int status,
            String code,
            String message
    ) throws IOException {

        response.setStatus(status);

        response.getWriter().write(jsonb.toJson(
                Map.of(
                        "success", false,
                        "code", code,
                        "message", message
                )
        ));
    }

    public static class DraftRequest {

        public java.math.BigDecimal offsetX;
        public java.math.BigDecimal offsetY;
        public java.math.BigDecimal rotation;
        public Long version;
    }
}