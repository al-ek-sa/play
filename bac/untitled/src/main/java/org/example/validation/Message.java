package org.example.validation;

import lombok.AllArgsConstructor;
import lombok.Getter;

@AllArgsConstructor
@Getter
public enum Message {
    EMPTY("Поле не может быть пустым", 0),
    NOT_NUMBER("Значение должно быть числом", 1),
    TOO_LONG("Слишком длинное значение", 2),
    X_OUT_OF_RANGE("X должен быть от -2 до 2", 3),
    Y_OUT_OF_RANGE("Y должен быть от -3 до 5", 3),
    R_OUT_OF_RANGE("R должен быть от 2 до 5", 3);


    private final String text;
    private final int priority;
}