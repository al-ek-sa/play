package org.example.service.newService;

import lombok.Data;
import org.example.dto.newDTO.ComparisonPointDTO;
import org.example.dto.newDTO.ComparisonPointRequestDTO;
import org.example.dto.newDTO.PointDTO;
import org.example.entity.ComparisonPointEntity;
import org.example.repository.newRepository.ComparisonPointRepository;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 *  Получение точек конкретного отчета
 */
@Service
@Data
public class ComparisonPointService {

    private final ComparisonPointRepository comparisonPoint;

    @Transactional(readOnly = true)
    public List<ComparisonPointDTO> comparisonPoint(UUID reportId) {

        return comparisonPoint.findAllByReport_IdOrderByXAscYAsc(reportId)
                .stream().map(this::toDTO).toList();
    }

    private ComparisonPointDTO toDTO(ComparisonPointEntity point) {

        boolean resultOne = point.isResultA();
        boolean resultTwo = point.isResultB();

        String type;

        if (resultOne && resultTwo) {
            type = "BOTH_HIT";
        } else if (!resultOne && !resultTwo) {
            type = "BOTH_MISS";
        } else if (!resultOne) {
            type = "BECAME_HIT";
        } else {
            type = "BECAME_MISS";
        }

        return new ComparisonPointDTO(
                new PointDTO(point.getX(), point.getY()),
                resultOne,
                resultTwo,
                type
        );
    }
}
