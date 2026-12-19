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
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ComparisonReportsService {

    private final AreaVersionRepository areaVersionRepository;
    private final ResultPointsService resultPoints;
    private final ComparisonReportService reportService;

    @Transactional
    public UUID compare(ComparisonPointRequestDTO requestDTO, UserEntity user) {

        if (requestDTO == null) {
            throw new IllegalArgumentException("Не заполнена форма сравнения");
        }

        if (user == null) {
            throw new IllegalArgumentException("Пользователь не авторизован");
        }

        BigDecimal r = requestDTO.r();

        if (r == null ||
                r.compareTo(new BigDecimal("2")) < 0 ||
                r.compareTo(new BigDecimal("5")) > 0) {

            throw new IllegalArgumentException(
                    "R должен находиться в диапазоне от 2 до 5"
            );
        }

        Integer versionOne = requestDTO.versionAreaOne();
        Integer versionTwo = requestDTO.versionAreaTwo();

        if (versionOne == null || versionOne <= 0) {
            throw new IllegalArgumentException("Выберите первую версию области");
        }

        if (versionTwo == null || versionTwo <= 0) {
            throw new IllegalArgumentException("Выберите вторую версию области");
        }

        AreaVersionEntity areaOne = areaVersionRepository
                .findByVersion(versionOne)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Версия " + versionOne + " не найдена"
                ));

        AreaVersionEntity areaTwo = areaVersionRepository
                .findByVersion(versionTwo)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Версия " + versionTwo + " не найдена"
                ));

        if (areaOne.getId().equals(areaTwo.getId())) {
            throw new IllegalArgumentException(
                    "Выбраны одинаковые версии"
            );
        }

        List<ComparisonPointDTO> points =
                resultPoints.comparisonPoint(areaOne, areaTwo, r);

        return reportService.save(points, areaOne, areaTwo, user, r);
    }
}