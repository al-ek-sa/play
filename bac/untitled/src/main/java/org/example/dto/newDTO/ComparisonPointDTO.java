package org.example.dto.newDTO;

public record ComparisonPointDTO(
        PointDTO point,
        boolean resultOne,
        boolean resultTwo,
        String type
    ) {
}
