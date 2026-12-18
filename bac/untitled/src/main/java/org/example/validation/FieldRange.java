package org.example.validation;

import lombok.AllArgsConstructor;
import lombok.Getter;

import java.math.BigDecimal;

@Getter
@AllArgsConstructor
public enum FieldRange {
    X(new BigDecimal(-2), new BigDecimal(2), Message.X_OUT_OF_RANGE),
    Y(new BigDecimal(-3), new BigDecimal(5), Message.Y_OUT_OF_RANGE),
    R(new BigDecimal(2), new BigDecimal(5), Message.R_OUT_OF_RANGE);

    private final BigDecimal min;
    private final BigDecimal max;
    private final Message message;
}