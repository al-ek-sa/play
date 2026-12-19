package org.example.repository.newRepository;

import org.example.entity.AreaVersionEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface AreaVersionRepository extends JpaRepository<AreaVersionEntity, UUID> {

    Optional<AreaVersionEntity> findByVersion(int version);

    List<AreaVersionEntity> findAllByOrderByVersionAsc();
}