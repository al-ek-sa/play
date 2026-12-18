package org.example.dto.newDTO;

import java.math.BigInteger;

public record ComparisonPointRequestDTO(
        BigInteger versionAreaOne,
        BigInteger versionAreaTwo
    ) {
}
