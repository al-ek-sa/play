package org.example.servlet;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.inject.Inject;
import jakarta.servlet.annotation.WebServlet;
import jakarta.servlet.http.HttpServlet;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.example.dto.AreaDTO;
import org.example.service.AdminService;
import org.example.service.HistoryAreaService;

import java.io.IOException;
import java.util.Set;
import java.util.UUID;

/**
 * Сервлет для административных операций:
 * создание области, получение истории версий,
 * удаление отдельной версии и очистка истории.
 */
@WebServlet("/internal/admin/area")
public class AdminServlet extends HttpServlet {

    private static final ObjectMapper OBJECT_MAPPER =
            new ObjectMapper();

    @Inject
    private AdminService adminService;

    @Inject
    private HistoryAreaService historyAreaService;

    @Inject
    private Validator validator;

    @Override
    protected void doPost(
            HttpServletRequest request,
            HttpServletResponse response
    ) throws IOException {

        configureResponse(response);

        UUID userId = getAuthenticatedUserId(request, response);

        if (userId == null) {
            return;
        }

        AreaDTO areaDTO;

        try {
            areaDTO = OBJECT_MAPPER.readValue(
                    request.getReader(),
                    AreaDTO.class
            );
        } catch (IOException e) {
            sendError(
                    response,
                    HttpServletResponse.SC_BAD_REQUEST,
                    "Некорректный JSON"
            );
            return;
        }

        Set<ConstraintViolation<AreaDTO>> violations =
                validator.validate(areaDTO);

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

        try {
            adminService.saveArea(areaDTO, userId);

            sendMessage(
                    response,
                    HttpServletResponse.SC_CREATED,
                    "Область успешно создана"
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
                    "Внутренняя ошибка сервера"
            );
        }
    }

    @Override
    protected void doGet(
            HttpServletRequest request,
            HttpServletResponse response
    ) throws IOException {

        configureResponse(response);

        UUID userId = getAuthenticatedUserId(request, response);

        if (userId == null) {
            return;
        }

        try {
            var history = historyAreaService.findAllByUser(userId);

            response.setStatus(HttpServletResponse.SC_OK);

            OBJECT_MAPPER.writeValue(
                    response.getWriter(),
                    history
            );

        } catch (SecurityException e) {
            sendError(
                    response,
                    HttpServletResponse.SC_FORBIDDEN,
                    e.getMessage()
            );

        } catch (Exception e) {
            sendError(
                    response,
                    HttpServletResponse.SC_INTERNAL_SERVER_ERROR,
                    "Не удалось получить историю областей"
            );
        }
    }

    @Override
    protected void doDelete(
            HttpServletRequest request,
            HttpServletResponse response
    ) throws IOException {

        configureResponse(response);

        UUID userId = getAuthenticatedUserId(request, response);

        if (userId == null) {
            return;
        }

        try {
            String versionParameter = request.getParameter("version");

            if (versionParameter == null) {
                historyAreaService.clear(userId);

                sendMessage(
                        response,
                        HttpServletResponse.SC_OK,
                        "История областей успешно очищена"
                );

                return;
            }

            int version;

            try {
                version = Integer.parseInt(versionParameter);

                if (version < 1) {
                    throw new NumberFormatException();
                }

            } catch (NumberFormatException e) {
                sendError(
                        response,
                        HttpServletResponse.SC_BAD_REQUEST,
                        "Некорректный номер версии"
                );
                return;
            }

            adminService.deleteArea(version, userId);

            sendMessage(
                    response,
                    HttpServletResponse.SC_OK,
                    "Версия области успешно удалена"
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
                    "Ошибка при удалении области"
            );
        }
    }

    /**
     * Проверяет наличие авторизованной сессии
     */
    private UUID getAuthenticatedUserId(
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
                new ErrorResponse(message)
        );
    }

    private void sendMessage(
            HttpServletResponse response,
            int status,
            String message
    ) throws IOException {

        response.setStatus(status);

        OBJECT_MAPPER.writeValue(
                response.getWriter(),
                new MessageResponse(message)
        );
    }

    public record ErrorResponse(String error) {}

    public record MessageResponse(String message) {}
}
