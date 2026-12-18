package org.example.repository.newRepository;

import org.example.entity.ComparisonPointEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.UUID;

@Repository
public interface ComparisonPointRepository extends JpaRepository<ComparisonPointEntity, UUID> {
    List<ComparisonPointEntity> findAllByReport_IdOrderByXAscYAsc(UUID reportId);
}
