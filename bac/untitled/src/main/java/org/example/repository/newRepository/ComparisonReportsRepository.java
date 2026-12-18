package org.example.repository.newRepository;

import org.example.entity.ComparisonReportsEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ComparisonReportsRepository
        extends JpaRepository<ComparisonReportsEntity, UUID> {
}