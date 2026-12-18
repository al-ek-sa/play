package org.example.service.newService;

import lombok.Data;
import org.example.repository.newRepository.ComparisonReportsRepository;
import org.springframework.stereotype.Service;

@Service
@Data
public class ComparisonReportsService {

    private final ComparisonReportsRepository comparisonReports;
}
