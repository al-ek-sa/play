package org.example.service.oldService;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.example.entity.UserEntity;

import java.util.UUID;

@ApplicationScoped
public class SessionService {

    @Inject
    private HttpServletRequest request;

    /**
     * Создание сессии после авторизации
     */
    public void openSession(UserEntity user) {
        HttpSession session = request.getSession(true);

        request.changeSessionId();

        session.setAttribute("userId", user.getId());
        session.setAttribute("username", user.getUsername());
        session.setAttribute("role", user.getRole());
    }

    /**
     * Завершение текущей сессии
     */
    public void closeSession() {
        HttpSession session = request.getSession(false);

        if (session != null) {
            session.invalidate();
        }
    }

    /**
     * Получение идентификатора авторизованного пользователя
     */
    public UUID getUserId() {
        HttpSession session = request.getSession(false);

        if (session == null) {
            return null;
        }

        Object userId = session.getAttribute("userId");

        return userId instanceof UUID uuid ? uuid : null;
    }

    /**
     * Проверка наличия пользовательской сессии
     */
    public boolean isAuthenticated() {
        return getUserId() != null;
    }

    /**
     * Получение роли пользователя
     */
    public Object getRole() {
        HttpSession session = request.getSession(false);

        return session == null ? null : session.getAttribute("role");
    }
}
