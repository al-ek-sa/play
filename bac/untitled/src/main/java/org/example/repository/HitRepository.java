package org.example.repository;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.example.entity.HitEntity;
import org.example.entity.UserEntity;

import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

@ApplicationScoped
public class HitRepository {

    @PersistenceContext
    private EntityManager entityManager;

    public void save(HitEntity hit) {
        entityManager.persist(hit);
    }

    public HitEntity findById(UUID id) {
        return entityManager.find(HitEntity.class, id);
    }

    public Stream<HitEntity> findAllByUser(UserEntity user) {
        return entityManager.createQuery(
                        """
                        SELECT h
                        FROM HitEntity h
                        WHERE h.user = :user
                        ORDER BY h.createdAt DESC, h.id DESC
                        """,
                        HitEntity.class
                )
                .setParameter("user", user)
                .getResultStream();
    }

    public long countByUser(UserEntity user) {
        return entityManager.createQuery(
                        """
                        SELECT COUNT(h)
                        FROM HitEntity h
                        WHERE h.user = :user
                        """,
                        Long.class
                )
                .setParameter("user", user)
                .getSingleResult();
    }

    /**
     * для истории методы и пагинации (по тз время, версия фигуры и результат)
     */
    public Stream<HitEntity> findByVersion(
            UUID userId,
            int version,
            int offset,
            int limit
    ) {
        return entityManager.createQuery(
                        """
                        SELECT h
                        FROM HitEntity h
                        WHERE h.user.id = :userId
                          AND h.areaVersion.version = :version
                        ORDER BY h.createdAt DESC, h.id DESC
                        """,
                        HitEntity.class
                )
                .setParameter("userId", userId)
                .setParameter("version", version)
                .setFirstResult(offset)
                .setMaxResults(limit)
                .getResultStream();
    }

    public Stream<HitEntity> findByTime(
            UUID userId,
            Instant from,
            Instant to,
            int offset,
            int limit
    ) {
        return entityManager.createQuery(
                        """
                        SELECT h
                        FROM HitEntity h
                        WHERE h.user.id = :userId
                          AND h.createdAt >= :from
                          AND h.createdAt <= :to
                        ORDER BY h.createdAt DESC, h.id DESC
                        """,
                        HitEntity.class
                )
                .setParameter("userId", userId)
                .setParameter("from", from)
                .setParameter("to", to)
                .setFirstResult(offset)
                .setMaxResults(limit)
                .getResultStream();
    }

    public Stream<HitEntity> findByResult(
            UUID userId,
            boolean hit,
            int offset,
            int limit
    ) {
        return entityManager.createQuery(
                        """
                        SELECT h
                        FROM HitEntity h
                        WHERE h.user.id = :userId
                          AND h.hit = :hit
                        ORDER BY h.createdAt DESC, h.id DESC
                        """,
                        HitEntity.class
                )
                .setParameter("userId", userId)
                .setParameter("hit", hit)
                .setFirstResult(offset)
                .setMaxResults(limit)
                .getResultStream();
    }

    public long countByVersion(UUID userId, int version) {
        return entityManager.createQuery(
                        """
                        SELECT COUNT(h)
                        FROM HitEntity h
                        WHERE h.user.id = :userId
                          AND h.areaVersion.version = :version
                        """,
                        Long.class
                )
                .setParameter("userId", userId)
                .setParameter("version", version)
                .getSingleResult();
    }

    public long countByResult(UUID userId, boolean hit) {
        return entityManager.createQuery(
                        """
                        SELECT COUNT(h)
                        FROM HitEntity h
                        WHERE h.user.id = :userId
                          AND h.hit = :hit
                        """,
                        Long.class
                )
                .setParameter("userId", userId)
                .setParameter("hit", hit)
                .getSingleResult();
    }

    public long countByTime(
            UUID userId,
            Instant from,
            Instant to
    ) {
        return entityManager.createQuery(
                        """
                        SELECT COUNT(h)
                        FROM HitEntity h
                        WHERE h.user.id = :userId
                          AND h.createdAt >= :from
                          AND h.createdAt <= :to
                        """,
                        Long.class
                )
                .setParameter("userId", userId)
                .setParameter("from", from)
                .setParameter("to", to)
                .getSingleResult();
    }

    public int clear(UserEntity user) {
        return entityManager.createQuery(
                        """
                        DELETE FROM HitEntity h
                        WHERE h.user = :user
                        """
                )
                .setParameter("user", user)
                .executeUpdate();
    }
}