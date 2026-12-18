package org.example.service.newService;

import lombok.RequiredArgsConstructor;
import org.example.repository.newRepository.ComparisonReportsRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class OneService {

    private final ComparisonReportsRepository comparisonReportsRepository;

//    @Transactional
//    public void delete() {
//        comparisonReportsRepository.delete
//    }
}
