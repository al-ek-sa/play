package org.example.servlet;

import com.fasterxml.jackson.databind.ObjectMapper;

import jakarta.inject.Inject;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;

import org.example.dto.oldDto.HitRequestDTO;
import org.example.exception.IdempotencyConflictException;
import org.example.service.oldService.IdempotencyService;

import java.io.IOException;
import java.util.List;
import java.util.Set;
import java.util.UUID;

@WebServlet("/internal/area-check/*")
public class AreaCheckServlet extends HttpServlet {

    private static final ObjectMapper OBJECT_MAPPER =
            new ObjectMapper();

    private static final int MAX_BATCH_SIZE = 500;

    private static final String IDEMPOTENCY_HEADER =
            "Idempotency-Key";

    private static final String REPLAY_HEADER =
            "Idempotency-Replayed";

    @Inject
    private IdempotencyService idempotencyService;

    @Inject
    private Validator validator;

    @Override
    protected void doPost(
            HttpServletRequest request,
            HttpServletResponse response
    ) throws IOException {

        prepareResponse(response);

        var session = request.getSession(false);

        if (session == null) {
            sendError(
                    response,
                    HttpServletResponse.SC_UNAUTHORIZED,
                    "Необходимо авторизоваться"
            );
            return;
        }

        Object sessionUserId = session.getAttribute("userId");

        if (!(sessionUserId instanceof UUID userId)) {
            sendError(
                    response,
                    HttpServletResponse.SC_UNAUTHORIZED,
                    "Необходимо авторизоваться"
            );
            return;
        }

        String path = request.getPathInfo();

        if (path == null || path.isEmpty() || "/".equals(path)) {
            handleSingle(request, response, userId);
            return;
        }

        switch (path) {

            case "/check", "/points/check", "/points" ->
                    handleSingle(request, response, userId);

            case "/batch", "/points/batch" ->
                    handleBatch(request, response, userId);

            default -> sendError(
                    response,
                    HttpServletResponse.SC_NOT_FOUND,
                    "Endpoint не найден: " + path
            );
        }
    }

    /**
     * Обработка одиночной проверки.
     */
    private void handleSingle(
            HttpServletRequest request,
            HttpServletResponse response,
            UUID userId
    ) throws IOException {

        HitRequestDTO dto;

        try {

            dto = OBJECT_MAPPER.readValue(
                    request.getReader(),
                    HitRequestDTO.class
            );

        } catch (Exception e) {

            sendError(
                    response,
                    HttpServletResponse.SC_BAD_REQUEST,
                    "Некорректный JSON"
            );

            return;
        }

        if (dto == null) {

            sendError(
                    response,
                    HttpServletResponse.SC_BAD_REQUEST,
                    "Тело запроса не может быть null"
            );

            return;
        }

        Set<ConstraintViolation<HitRequestDTO>> violations =
                validator.validate(dto);

        if (!violations.isEmpty()) {
            sendValidationErrors(response, violations);
            return;
        }

        UUID idempotencyKey;

        try {

            idempotencyKey = parseIdempotencyKey(request);

        } catch (IllegalArgumentException e) {

            sendError(
                    response,
                    HttpServletResponse.SC_BAD_REQUEST,
                    e.getMessage()
            );

            return;
        }

        try {

            IdempotencyService.ExecutionResponse result =
                    idempotencyService.executeSingle(
                            dto,
                            userId,
                            idempotencyKey
                    );

            writeExecutionResponse(response, result);

        } catch (IdempotencyConflictException e) {

            sendError(
                    response,
                    HttpServletResponse.SC_CONFLICT,
                    e.getMessage()
            );

        } catch (IllegalStateException e) {

            sendError(
                    response,
                    HttpServletResponse.SC_CONFLICT,
                    e.getMessage()
            );

        } catch (IllegalArgumentException e) {

            sendError(
                    response,
                    HttpServletResponse.SC_BAD_REQUEST,
                    e.getMessage()
            );
        } catch (SecurityException e) {
            sendError(response, HttpServletResponse.SC_FORBIDDEN, e.getMessage());
        } catch (Exception e) {
            sendError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Внутренняя ошибка при проверке точки");
        }
    }

    /**
     * Обработка пакетной проверки.
     */
    private void handleBatch(
            HttpServletRequest request,
            HttpServletResponse response,
            UUID userId
    ) throws IOException {

        List<HitRequestDTO> requests;

        try {

            requests = OBJECT_MAPPER.readValue(
                    request.getReader(),
                    OBJECT_MAPPER.getTypeFactory()
                            .constructCollectionType(
                                    List.class,
                                    HitRequestDTO.class
                            )
            );

        } catch (Exception e) {

            sendError(
                    response,
                    HttpServletResponse.SC_BAD_REQUEST,
                    "Некорректный JSON: ожидается массив точек"
            );

            return;
        }

        if (requests == null || requests.isEmpty()) {

            sendError(
                    response,
                    HttpServletResponse.SC_BAD_REQUEST,
                    "Список точек пуст"
            );

            return;
        }

        if (requests.size() > MAX_BATCH_SIZE) {

            sendError(
                    response,
                    HttpServletResponse.SC_REQUEST_ENTITY_TOO_LARGE,
                    "Размер пакета не должен превышать "
                            + MAX_BATCH_SIZE + " точек"
            );

            return;
        }

        for (int i = 0; i < requests.size(); i++) {

            HitRequestDTO dto = requests.get(i);

            if (dto == null) {

                sendError(
                        response,
                        HttpServletResponse.SC_BAD_REQUEST,
                        "Точка с индексом " + i + " не может быть null"
                );

                return;
            }

            Set<ConstraintViolation<HitRequestDTO>> violations =
                    validator.validate(dto);

            if (!violations.isEmpty()) {
                sendValidationErrors(response, violations);
                return;
            }
        }

        UUID idempotencyKey;

        try {

            idempotencyKey = parseIdempotencyKey(request);

        } catch (IllegalArgumentException e) {

            sendError(
                    response,
                    HttpServletResponse.SC_BAD_REQUEST,
                    e.getMessage()
            );

            return;
        }

        try {

            IdempotencyService.ExecutionResponse result =
                    idempotencyService.executeBatch(
                            requests,
                            userId,
                            idempotencyKey
                    );

            writeExecutionResponse(response, result);

        } catch (IdempotencyConflictException e) {

            sendError(
                    response,
                    HttpServletResponse.SC_CONFLICT,
                    e.getMessage()
            );

        } catch (IllegalStateException e) {

            sendError(
                    response,
                    HttpServletResponse.SC_CONFLICT,
                    e.getMessage()
            );

        } catch (IllegalArgumentException e) {

            sendError(
                    response,
                    HttpServletResponse.SC_BAD_REQUEST,
                    e.getMessage()
            );
        } catch (SecurityException e) {
            sendError(response, HttpServletResponse.SC_FORBIDDEN, e.getMessage());
        } catch (Exception e) {
            sendError(response, HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Внутренняя ошибка при пакетной проверке");
        }
    }

    /**
     * Получает UUID, переданный клиентом.
     *
     * Сервер никогда не генерирует Idempotency-Key.
     */
    private UUID parseIdempotencyKey(
            HttpServletRequest request
    ) {

        String header = request.getHeader(IDEMPOTENCY_HEADER);

        if (header == null || header.isBlank()) {

            throw new IllegalArgumentException(
                    "Отсутствует заголовок Idempotency-Key"
            );
        }

        String value = header.trim();

        if (!value.matches(
                "(?i)^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$"
        )) {

            throw new IllegalArgumentException(
                    "Некорректный Idempotency-Key: ожидается UUID"
            );
        }

        return UUID.fromString(value);
    }

    /**
     * Отправляет первоначальный или повторно воспроизведённый ответ.
     */
    private void writeExecutionResponse(
            HttpServletResponse response,
            IdempotencyService.ExecutionResponse result
    ) throws IOException {

        response.setStatus(result.status());

        response.setHeader(
                REPLAY_HEADER,
                Boolean.toString(result.replayed())
        );

        response.getWriter().write(result.body());
    }

    private void sendValidationErrors(
            HttpServletResponse response,
            Set<? extends ConstraintViolation<?>> violations
    ) throws IOException {

        response.setStatus(HttpServletResponse.SC_BAD_REQUEST);

        List<String> errors = violations.stream()
                .map(ConstraintViolation::getMessage)
                .toList();

        OBJECT_MAPPER.writeValue(
                response.getWriter(),
                new ValidationErrorResponse(errors)
        );
    }

    private void sendError(
            HttpServletResponse response,
            int status,
            String message
    ) throws IOException {

        response.setStatus(status);

        OBJECT_MAPPER.writeValue(
                response.getWriter(),
                new ErrorResponse(message)
        );
    }

    private void prepareResponse(
            HttpServletResponse response
    ) {

        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
    }

    public record ErrorResponse(String error) {}

    public record ValidationErrorResponse(List<String> errors) {}
}