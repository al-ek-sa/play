package org.example.repository;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.example.entity.AreaVersionEntity;
import org.example.entity.UserEntity;

import java.util.UUID;
import java.util.stream.Stream;

@ApplicationScoped
public class AreaVersionRepository {

    @PersistenceContext
    private EntityManager entityManager;

    public void save(AreaVersionEntity areaVersion) {
        entityManager.persist(areaVersion);
    }

    public int clear(UserEntity userEntity) {
        return entityManager.createQuery(
                        """
                        DELETE FROM AreaVersionEntity h
                        WHERE h.user = :user
                        """
                )
                .setParameter("user", userEntity)
                .executeUpdate();
    }

    /**
     * Получение последнего номера версии.
     */
    public int getLastVersion() {
        Integer version = entityManager.createQuery(
                """
                SELECT MAX(a.version)
                FROM AreaVersionEntity a
                """,
                Integer.class
        ).getSingleResult();

        return version == null ? 0 : version;
    }

    /**
     * Поиск версии по ID.
     */
    public AreaVersionEntity findById(UUID id) {
        return entityManager.find(AreaVersionEntity.class, id);
    }

    /**
     * Получение активной версии области.
     */
    public AreaVersionEntity findActive() {
        return entityManager.createQuery(
                        """
                        SELECT a
                        FROM AreaVersionEntity a
                        WHERE a.active = true
                        ORDER BY a.version DESC
                        """,
                        AreaVersionEntity.class
                )
                .setMaxResults(1)
                .getResultStream()
                .findFirst()
                .orElse(null);
    }

    /**
     * Получение всех версий, созданных редактором.
     */
    public Stream<AreaVersionEntity> findAllByAuthor(UserEntity author) {
        return entityManager.createQuery(
                        """
                        SELECT a
                        FROM AreaVersionEntity a
                        WHERE a.createdBy = :author
                        ORDER BY a.version DESC
                        """,
                        AreaVersionEntity.class
                )
                .setParameter("author", author)
                .getResultStream();
    }

    /**
     * Удаление версии редактора.
     */
    public int deleteByVersion(int version, UserEntity author) {
        return entityManager.createQuery(
                        """
                        DELETE FROM AreaVersionEntity a
                        WHERE a.version = :version
                          AND a.createdBy = :author
                        """
                )
                .setParameter("version", version)
                .setParameter("author", author)
                .executeUpdate();
    }
}