package org.example.service.newService;

import lombok.RequiredArgsConstructor;
import org.example.dto.newDTO.ReportListItemDTO;
import org.example.dto.newDTO.ReportsPageDTO;
import org.example.dto.newDTO.ReportsStatisticsDTO;
import org.example.entity.ComparisonReportsEntity;
import org.example.entity.UserEntity;
import org.example.repository.newRepository.ComparisonReportsRepository;
import org.example.repository.newRepository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ReportsService {

    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm");
    private final ComparisonReportsRepository reportsRepository;
    private final UserRepository userRepository;

    @Transactional(readOnly = true)
    public ReportsPageDTO getReportsPage(UUID userId) {

        UserEntity user = requireEnabledUser(userId);

        List<ComparisonReportsEntity> reports =
                reportsRepository.findAllByUser_IdOrderByCreatedAtDesc(
                        user.getId()
                );

        List<ReportListItemDTO> pageReports = reports.stream()
                .map(this::reportListItemDTO)
                .toList();

        ReportsStatisticsDTO statistic = calculateStatistics(reports);

        String date = formatDate(user.getReportsClearedAt());

        return new ReportsPageDTO(
                pageReports,
                statistic,
                date
        );
    }

    @Transactional(readOnly = true)
    public boolean isEnabledUser(UUID userId) {

        return userId != null &&
                userRepository.findByIdAndEnabledTrue(userId).isPresent();
    }

    @Transactional
    public void clearReports(UUID userId) {
        UserEntity user = requireEnabledUser(userId);

        List<ComparisonReportsEntity> reports = reportsRepository.findAllByUser_IdOrderByCreatedAtDesc(user.getId());

        reportsRepository.deleteAll(reports);

        user.setReportsClearedAt(Instant.now());

        userRepository.save(user);
    }

    private UserEntity requireEnabledUser(UUID userId) {
        if (userId == null) {
            throw new IllegalStateException("Пользователь не авторизован");
        }

        return userRepository.findByIdAndEnabledTrue(userId)
                .orElseThrow(() -> new IllegalStateException(
                        "Пользователь не найден или отключён"
                ));
    }

    private ReportListItemDTO reportListItemDTO(ComparisonReportsEntity report) {
        return new ReportListItemDTO(
                report.getId(),
                report.getAreaVersionOne().getVersion(),
                report.getAreaVersionTwo().getVersion(),
                report.getR(),
                formatDate(report.getCreatedAt())
        );
    }

    private ReportsStatisticsDTO calculateStatistics(List<ComparisonReportsEntity> reports) {
        long bothHit = reports.stream().mapToLong(ComparisonReportsEntity::getBothHitCount)
                .sum();

        long bothMiss = reports.stream()
                .mapToLong(ComparisonReportsEntity::getBothMissCount)
                .sum();

        long becameHit = reports.stream()
                .mapToLong(ComparisonReportsEntity::getBecameHitCount)
                .sum();

        long becameMiss = reports.stream()
                .mapToLong(ComparisonReportsEntity::getBecameMissCount)
                .sum();

        long totalPoints = bothHit + bothMiss + becameHit + becameMiss;

        return new ReportsStatisticsDTO(
                totalPoints,
                bothHit,
                bothMiss,
                becameHit,
                becameMiss
        );
    }

    private String formatDate(Instant instant) {
        if (instant == null) {
            return null;
        }

        return DATE_FORMAT.format(instant.atZone(ZoneId.systemDefault()));
    }
}