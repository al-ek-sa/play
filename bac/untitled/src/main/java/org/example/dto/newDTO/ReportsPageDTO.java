package org.example.dto.newDTO;

import java.util.List;

public record ReportsPageDTO(
        List<ReportListItemDTO> pageReports,
        ReportsStatisticsDTO statistic,
        String lastClearedAtText
) {
}
