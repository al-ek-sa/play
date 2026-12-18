package org.example.repository.oldRepository;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.example.entity.DraftUserEntity;
import org.example.entity.UserEntity;

import java.util.Optional;

@ApplicationScoped
public class DraftUserRepository {

    @PersistenceContext
    private EntityManager entityManager;

    public void save(DraftUserEntity draftUser) {
        entityManager.persist(draftUser);
        entityManager.flush();
    }

    public Optional<DraftUserEntity> getLastVersionByUser(UserEntity user) {
        return entityManager.createQuery(
                        """
                        SELECT d
                        FROM DraftUserEntity d
                        WHERE d.user = :user
                        """,
                        DraftUserEntity.class
                )
                .setParameter("user", user)
                .setMaxResults(1)
                .getResultList()
                .stream()
                .findFirst();
    }

    public void update(DraftUserEntity draftUser) {
        entityManager.merge(draftUser);
        entityManager.flush();
    }
}