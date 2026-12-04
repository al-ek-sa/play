package org.example.jsf;

import jakarta.faces.application.FacesMessage;
import jakarta.faces.context.FacesContext;
import jakarta.faces.view.ViewScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.validation.constraints.NotNull;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import org.example.entity.AreaVersionEntity;
import org.example.service.HistoryAreaService;

import org.primefaces.model.LazyDataModel;

import java.io.Serializable;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

@Named
@ViewScoped
@Getter
@Setter
@NoArgsConstructor
public class EditorBean implements Serializable {

    @Inject
    private HistoryAreaService historyAreaService;

    @NotNull(message = "offsetX обязателен для заполнения")
    private BigDecimal offsetX;

    @NotNull(message = "offsetY обязателен для заполнения")
    private BigDecimal offsetY;

    @NotNull(message = "rotation обязателен для заполнения")
    private BigDecimal rotation;

    private LazyDataModel<AreaVersionEntity> historyModel;

    private static final DateTimeFormatter DATE_FORMATTER =
            DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm:ss")
                    .withZone(ZoneId.systemDefault());

    public String formatDate(Instant instant) {
        if (instant == null) {
            return "";
        }

        return DATE_FORMATTER.format(instant);
    }

    public void clearHistory() {
        try {


            historyModel.setWrappedData(null);

            FacesContext.getCurrentInstance().addMessage(
                    null,
                    new FacesMessage(
                            FacesMessage.SEVERITY_INFO,
                            "История очищена",
                            null
                    )
            );

        } catch (RuntimeException e) {
            FacesContext.getCurrentInstance().addMessage(
                    null,
                    new FacesMessage(
                            FacesMessage.SEVERITY_ERROR,
                            "Не удалось очистить историю",
                            e.getMessage()
                    )
            );
        }
    }

    private UUID getUserId() {
        Object userId = FacesContext.getCurrentInstance()
                .getExternalContext()
                .getSessionMap()
                .get("userId");

        if (userId instanceof UUID uuid) {
            return uuid;
        }

        throw new IllegalStateException(
                "Пользователь не авторизован"
        );
    }

    public void saveArea() {
    }

    public String logout() {
        FacesContext.getCurrentInstance()
                .getExternalContext()
                .invalidateSession();

        return "/login.xhtml?faces-redirect=true";
    }
}