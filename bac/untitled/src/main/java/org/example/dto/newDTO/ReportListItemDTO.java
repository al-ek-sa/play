package org.example.dto.newDTO;

import java.math.BigDecimal;
import java.util.UUID;

public record ReportListItemDTO(UUID id, int versionOne, int versionTwo,
                                BigDecimal r, String createdAtText) {
}
