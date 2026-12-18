package org.example.repository.newRepository;

import org.example.entity.ComparisonReportsEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ComparisonReportsRepository
        extends JpaRepository<ComparisonReportsEntity, UUID> {
    long deleteAllByUser_Id(UUID userId);

    Optional<ComparisonReportsEntity> findByIdAndUser_Id(
            UUID reportId,
            UUID userId
    );

    List<ComparisonReportsEntity> findAllByUser_IdOrderByCreatedAtDesc(UUID userId);
}