package org.example.service.newService;

import lombok.RequiredArgsConstructor;
import org.example.dto.newDTO.ComparisonPointRequestDTO;
import org.example.entity.AreaVersionEntity;
import org.example.repository.newRepository.AreaVersionRepository;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class ComparisonReportsService {

    private final AreaVersionRepository areaVersionRepository;
    private final ResultPointsService resultPoints;
    private final ComparisonReportService reportService;


    public void compare(ComparisonPointRequestDTO requestDTO) {
        AreaVersionEntity areaOne = areaVersionRepository.findBy();
        AreaVersionEntity areaTwo = areaVersionRepository.findBy();


    }
}
