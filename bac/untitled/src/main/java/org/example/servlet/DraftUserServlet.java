package org.example.servlet;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.inject.Inject;
import jakarta.persistence.OptimisticLockException;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.example.dto.DraftUserDTO;
import org.example.entity.DraftUserEntity;
import org.example.service.DraftUserService;

import java.io.IOException;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

@WebServlet("/internal/user/draft")
public class DraftUserServlet extends HttpServlet {

    private static final ObjectMapper OBJECT_MAPPER =
            new ObjectMapper();

    @Inject
    private DraftUserService draftService;

    @Inject
    private Validator validator;

    /**
     * Получение пользовательского черновика
     */
    @Override
    protected void doGet(
            HttpServletRequest request,
            HttpServletResponse response
    ) throws IOException {

        configureResponse(response);

        UUID userId = getUserId(request, response);

        if (userId == null) {
            return;
        }

        try {
            Optional<DraftUserEntity> optionalDraft =
                    draftService.getDraft(userId);

            if (optionalDraft.isEmpty()) {
                sendError(
                        response,
                        HttpServletResponse.SC_NOT_FOUND,
                        "Черновик не найден"
                );
                return;
            }

            DraftUserEntity draft = optionalDraft.get();

            response.setStatus(HttpServletResponse.SC_OK);

            OBJECT_MAPPER.writeValue(
                    response.getWriter(),
                    Map.of(
                            "x", draft.getX(),
                            "y", draft.getY(),
                            "r", draft.getR(),
                            "version", draft.getVersion()
                    )
            );

        } catch (SecurityException e) {
            sendError(
                    response,
                    HttpServletResponse.SC_FORBIDDEN,
                    e.getMessage()
            );

        } catch (IllegalArgumentException e) {
            sendError(
                    response,
                    HttpServletResponse.SC_BAD_REQUEST,
                    e.getMessage()
            );

        } catch (Exception e) {
            sendError(
                    response,
                    HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Не удалось получить черновик"
            );
        }
    }

    /**
     * Создание или обновление пользовательского черновика
     */
    @Override
    protected void doPost(
            HttpServletRequest request,
            HttpServletResponse response
    ) throws IOException {

        configureResponse(response);

        UUID userId = getUserId(request, response);

        if (userId == null) {
            return;
        }

        JsonNode json;

        try {
            json = OBJECT_MAPPER.readTree(request.getReader());

        } catch (IOException e) {
            sendError(
                    response,
                    HttpServletResponse.SC_BAD_REQUEST,
                    "Некорректный JSON"
            );
            return;
        }

        if (json == null || !json.isObject()) {
            sendError(
                    response,
                    HttpServletResponse.SC_BAD_REQUEST,
                    "Ожидается JSON-объект"
            );
            return;
        }

        DraftUserDTO draftDTO;

        try {
            draftDTO = OBJECT_MAPPER.treeToValue(
                    json,
                    DraftUserDTO.class
            );

        } catch (Exception e) {
            sendError(
                    response,
                    HttpServletResponse.SC_BAD_REQUEST,
                    "Некорректные данные черновика"
            );
            return;
        }

        Set<ConstraintViolation<DraftUserDTO>> violations =
                validator.validate(draftDTO);

        if (!violations.isEmpty()) {
            String errorMessage = violations.stream()
                    .map(ConstraintViolation::getMessage)
                    .findFirst()
                    .orElse("Ошибка валидации");

            sendError(
                    response,
                    HttpServletResponse.SC_BAD_REQUEST,
                    errorMessage
            );
            return;
        }

        Long expectedVersion = null;

        JsonNode versionNode = json.get("version");

        if (versionNode != null && !versionNode.isNull()) {

            if (!versionNode.canConvertToLong()
                    || versionNode.longValue() < 0) {

                sendError(
                        response,
                        HttpServletResponse.SC_BAD_REQUEST,
                        "Некорректная версия черновика"
                );
                return;
            }

            expectedVersion = versionNode.longValue();
        }

        try {
            long version = draftService.saveOrUpdate(
                    draftDTO,
                    userId,
                    expectedVersion
            );

            response.setStatus(HttpServletResponse.SC_OK);

            OBJECT_MAPPER.writeValue(
                    response.getWriter(),
                    Map.of(
                            "message", "Черновик успешно сохранён",
                            "version", version
                    )
            );

        } catch (OptimisticLockException e) {
            sendError(
                    response,
                    HttpServletResponse.SC_CONFLICT,
                    e.getMessage()
            );

        } catch (SecurityException e) {
            sendError(
                    response,
                    HttpServletResponse.SC_FORBIDDEN,
                    e.getMessage()
            );

        } catch (IllegalArgumentException e) {
            sendError(
                    response,
                    HttpServletResponse.SC_BAD_REQUEST,
                    e.getMessage()
            );

        } catch (Exception e) {
            sendError(
                    response,
                    HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Не удалось сохранить черновик"
            );
        }
    }

    /**
     * Получение идентификатора пользователя из HTTP-сессии
     */
    private UUID getUserId(
            HttpServletRequest request,
            HttpServletResponse response
    ) throws IOException {

        var session = request.getSession(false);

        if (session == null) {
            sendError(
                    response,
                    HttpServletResponse.SC_UNAUTHORIZED,
                    "Необходимо авторизоваться"
            );
            return null;
        }

        Object sessionUserId = session.getAttribute("userId");

        if (!(sessionUserId instanceof UUID userId)) {
            sendError(
                    response,
                    HttpServletResponse.SC_UNAUTHORIZED,
                    "Необходимо авторизоваться"
            );
            return null;
        }

        return userId;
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
            String message
    ) throws IOException {

        response.setStatus(status);

        OBJECT_MAPPER.writeValue(
                response.getWriter(),
                Map.of("error", message)
        );
    }
}
