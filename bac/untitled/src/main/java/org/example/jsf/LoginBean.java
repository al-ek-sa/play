package org.example.jsf;

import jakarta.faces.application.FacesMessage;
import jakarta.faces.context.FacesContext;
import jakarta.faces.view.ViewScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.example.entity.UserEntity;
import org.example.service.AuthService;
import org.example.service.SessionService;

import java.io.Serializable;
import java.util.UUID;

@Named
@ViewScoped
@Getter
@Setter
@NoArgsConstructor
public class LoginBean implements Serializable {

    @Inject
    private AuthService authService;

    @Inject
    private SessionService sessionService;

    @NotBlank(message = "Логин обязателен")
    @Size(max = 50, message = "Логин не должен превышать 50 символов")
    private String login;

    @NotBlank(message = "Пароль обязателен")
    @Size(min = 8, max = 128,
            message = "Пароль должен содержать от 8 до 128 символов")
    private String password;

    /**
     * Авторизация пользователя
     */
    public String authenticate() {
        try {
            UserEntity user = authService.login(
                    login.trim(),
                    password
            );

            sessionService.openSession(user);

            return getRedirectByRole(user);

        } catch (IllegalArgumentException exception) {
            addErrorMessage(exception.getMessage());
            return null;
        }
    }

    /**
     * Завершение пользовательской сессии
     */
    public String logout() {
        UUID userId = sessionService.getUserId();

        try {
            if (userId != null) {
                authService.exit(userId);
            }

            sessionService.closeSession();

            return "/login.xhtml?faces-redirect=true";

        } catch (IllegalArgumentException exception) {
            addErrorMessage(exception.getMessage());
            return null;
        }
    }

    /**
     * Перенаправление в зависимости от роли пользователя
     */
    private String getRedirectByRole(UserEntity user) {
        if ("ADMIN".equals(user.getRole().toString())) {
            return "/auth.xhtml?faces-redirect=true";
        }

        return "/user.xhtml?faces-redirect=true";
    }

    /**
     * Добавление сообщения об ошибке
     */
    private void addErrorMessage(String message) {
        FacesContext.getCurrentInstance().addMessage(
                null,
                new FacesMessage(
                        FacesMessage.SEVERITY_ERROR,
                        message,
                        null
                )
        );
    }
}
