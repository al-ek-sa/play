package org.example.dto.newDTO;

import java.math.BigDecimal;

public record ComparisonPointRequestDTO(
        int versionAreaOne,
        int versionAreaTwo,
        BigDecimal r
    ) {
}
