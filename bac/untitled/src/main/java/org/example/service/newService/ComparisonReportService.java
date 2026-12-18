package org.example.service.newService;

import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.example.dto.newDTO.ComparisonPointDTO;
import org.example.entity.AreaVersionEntity;
import org.example.entity.ComparisonPointEntity;
import org.example.entity.ComparisonReportsEntity;
import org.example.entity.UserEntity;
import org.example.repository.newRepository.ComparisonPointRepository;
import org.example.repository.newRepository.ComparisonReportsRepository;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ComparisonReportService {

    private final ComparisonReportsRepository comparisonReportsRepository;
    private final ComparisonPointRepository comparisonPointRepository;

    @Transactional
    public UUID save(List<ComparisonPointDTO> points, AreaVersionEntity versionOne, AreaVersionEntity versionTwo, UserEntity user, BigDecimal r) {

        ComparisonReportsEntity report = new ComparisonReportsEntity(
                user,
                versionOne,
                versionTwo,
                r
        );

        int bothHit = 0;
        int bothMiss = 0;
        int becameHit = 0;
        int becameMiss = 0;

        for (ComparisonPointDTO point : points) {
            boolean resultOne = point.resultOne();
            boolean resultTwo = point.resultTwo();

            if (resultOne && resultTwo) {
                bothHit++;
            } else if (!resultOne && !resultTwo) {
                bothMiss++;
            } else if (!resultOne) {
                becameHit++;
            } else {
                becameMiss++;
            }
            ComparisonPointEntity comparisonPoint = new ComparisonPointEntity(point.point().x(), point.point().y(), point.resultOne(), point.resultTwo());
            report.addPoint(comparisonPoint);
        }

        report.setBothHitCount(bothHit);
        report.setBothMissCount(bothMiss);
        report.setBecameHitCount(becameHit);
        report.setBecameMissCount(becameMiss);

        ComparisonReportsEntity savedReport = comparisonReportsRepository.save(report);

        return savedReport.getId();
    }
}
