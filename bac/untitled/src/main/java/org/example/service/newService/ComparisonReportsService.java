package org.example.service.newService;

import lombok.RequiredArgsConstructor;
import org.example.dto.newDTO.ComparisonPointDTO;
import org.example.dto.newDTO.ComparisonPointRequestDTO;
import org.example.entity.AreaVersionEntity;
import org.example.entity.UserEntity;
import org.example.repository.newRepository.AreaVersionRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

@Service
@RequiredArgsConstructor
public class ComparisonReportsService {

    private final AreaVersionRepository areaVersionRepository;
    private final ResultPointsService resultPoints;
    private final ComparisonReportService reportService;

    @Transactional
    public void compare(ComparisonPointRequestDTO requestDTO, UserEntity user) {

        BigDecimal r = requestDTO.r();

        if (r == null || r.compareTo(new BigDecimal("2")) < 0 || r.compareTo(new BigDecimal("5")) > 0) {
            throw new IllegalArgumentException("R должен находиться в диапазоне от 2 до 5");
        }

        AreaVersionEntity areaOne = areaVersionRepository.findByVersion(requestDTO.versionAreaOne()).orElseThrow(() ->
                new IllegalArgumentException(
                        "Версия " + requestDTO.versionAreaOne() + " не найдена"
                ));

        AreaVersionEntity areaTwo = areaVersionRepository.findByVersion(requestDTO.versionAreaTwo()).orElseThrow(() ->
                new IllegalArgumentException(
                        "Версия " + requestDTO.versionAreaOne() + " не найдена"
                ));

        if (areaOne.getId().equals(areaTwo.getId())) {
            throw new IllegalArgumentException(
                    "Выбраны одинаковые версии"
            );
        }

        List<ComparisonPointDTO> points = resultPoints.comparisonPoint(areaOne, areaTwo, r);

        reportService.save(points, areaOne, areaTwo, user, r);
    }
}
