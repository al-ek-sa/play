package org.example.jsf;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.faces.application.FacesMessage;
import jakarta.faces.context.FacesContext;
import jakarta.faces.view.ViewScoped;
import jakarta.inject.Inject;
import jakarta.inject.Named;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.example.dto.oldDto.HitRequestDTO;
import org.example.service.oldService.HitService;
import org.example.service.oldService.IdempotencyService;

import java.io.Serializable;
import java.math.BigDecimal;
import java.util.UUID;

@Named
@ViewScoped
@Getter
@Setter
@NoArgsConstructor
public class UserBean implements Serializable {

    @Inject
    private IdempotencyService idempotencyService;

    private static final ObjectMapper JSON = new ObjectMapper();

    @NotNull(message = "R обязателен")
    @DecimalMin(value = "0", inclusive = false, message = "R должен быть положительным")
    @DecimalMax(value = "100", message = "R должен быть не больше 100")
    private BigDecimal r;

    @NotNull(message = "X обязателен")
    @DecimalMin(value = "-100", message = "X должен быть не меньше -100")
    @DecimalMax(value = "100", message = "X должен быть не больше 100")
    private BigDecimal x;

    @NotNull(message = "Y обязателен")
    @DecimalMin(value = "-100", message = "Y должен быть не меньше -100")
    @DecimalMax(value = "100", message = "Y должен быть не больше 100")
    private BigDecimal y;

    private Boolean lastHit;
    private BigDecimal lastOffsetX;
    private BigDecimal lastOffsetY;
    private BigDecimal lastRotation;
    private Integer lastAreaVersion;

    public void checkPoint() {
        lastHit = null;
        FacesContext context = FacesContext.getCurrentInstance();
        try {
            HttpSession session = (HttpSession) context.getExternalContext().getSession(false);
            Object identity = session == null ? null : session.getAttribute("userId");
            if (identity == null) {
                context.addMessage(null, new FacesMessage(
                        FacesMessage.SEVERITY_ERROR, "Сессия истекла. Войдите снова.", null));
                return;
            }

            UUID userId = identity instanceof UUID uuid
                    ? uuid : UUID.fromString(identity.toString());

            IdempotencyService.ExecutionResponse execution = idempotencyService.executeSingle(
                    new HitRequestDTO(x, y, r),
                    userId,
                    UUID.randomUUID()
            );
            HitService.HitResult result = JSON.readValue(
                    execution.body(), HitService.HitResult.class
            );

            lastHit = result.hit();
            lastOffsetX = result.offsetX();
            lastOffsetY = result.offsetY();
            lastRotation = result.rotation();
            lastAreaVersion = result.areaVersion();

            context.addMessage(null, new FacesMessage(
                    FacesMessage.SEVERITY_INFO,
                    result.hit() ? "Точка попала в область" : "Точка не попала в область",
                    null
            ));
        } catch (SecurityException | IllegalArgumentException exception) {
            context.addMessage(null, new FacesMessage(
                    FacesMessage.SEVERITY_ERROR, exception.getMessage(), null));
        } catch (Exception exception) {
            context.addMessage(null, new FacesMessage(
                    FacesMessage.SEVERITY_ERROR, "Не удалось выполнить проверку точки.", null));
        }
    }
}
