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
import org.example.service.oldService.AuthService;

import java.io.Serializable;
import java.util.Objects;

@Named
@ViewScoped
@Getter
@Setter
@NoArgsConstructor
public class RegisterBean implements Serializable {

    @Inject
    private AuthService authService;

    @NotBlank(message = "Логин обязателен")
    @Size(min = 3, max = 32, message = "Логин должен содержать от 3 до 32 символов")
    private String login;

    @NotBlank(message = "Пароль обязателен")
    @Size(min = 8, max = 128, message = "Пароль должен содержать от 8 до 128 символов")
    private String password;

    @NotBlank(message = "Подтверждение пароля обязательно")
    private String confirmPassword;

    public String register() {
        if (!Objects.equals(password, confirmPassword)) {
            addErrorMessage("Пароли не совпадают");
            FacesContext.getCurrentInstance().validationFailed();
            return null;
        }

        try {
            authService.register(login, password);

            FacesContext.getCurrentInstance().addMessage(
                    null,
                    new FacesMessage(
                            FacesMessage.SEVERITY_INFO,
                            "Регистрация успешно завершена",
                            null
                    )
            );

            return "/user.xhtml?faces-redirect=true";

        } catch (IllegalArgumentException exception) {
            addErrorMessage(exception.getMessage());
            FacesContext.getCurrentInstance().validationFailed();
            return null;
        }
    }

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