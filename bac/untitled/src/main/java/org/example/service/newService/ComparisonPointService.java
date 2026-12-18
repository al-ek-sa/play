package org.example.service.newService;

import lombok.Data;
import org.example.dto.newDTO.ComparisonPointDTO;
import org.example.dto.newDTO.ComparisonPointRequestDTO;
import org.example.repository.newRepository.ComparisonPointRepository;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@Data
public class ComparisonPointService {

    private final ComparisonPointRepository comparisonPoint;

    public List<ComparisonPointDTO> comparisonPoint(ComparisonPointRequestDTO comparisonPointRequestDTO) {


        return
    }
}
