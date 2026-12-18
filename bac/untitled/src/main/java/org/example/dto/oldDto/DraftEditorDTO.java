package org.example.dto.oldDto;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record DraftEditorDTO(
        @NotNull(message = "Смещение по X обязательно")
        BigDecimal offsetX,

        @NotNull(message = "Смещение по Y обязательно")
        BigDecimal offsetY,

        @NotNull(message = "Угол поворота обязателен")
        @DecimalMax(value = "360", message = "Угол не должен превышать 360 градусов")
        @DecimalMin(value = "-360", message = "Угол не должен быть меньше -360 градусов")
        BigDecimal rotation
) {}
