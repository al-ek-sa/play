package org.example.dto.newDTO;

public record ReportsStatisticsDTO(long totalPoints,
                                   long bothHit,
                                   long bothMiss,
                                   long becameHit,
                                   long becameMiss) {
}
