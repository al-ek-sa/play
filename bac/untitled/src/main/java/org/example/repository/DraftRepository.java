package org.example.repository;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.example.entity.DraftAuthorEntity;
import org.example.entity.UserEntity;

import java.util.Optional;

@ApplicationScoped
public class DraftRepository {

    @PersistenceContext
    private EntityManager entityManager;

    public void save(DraftAuthorEntity draftAuthor) {
        entityManager.persist(draftAuthor);
    }

    public Optional<DraftAuthorEntity> getLastVersionByUser(UserEntity user) {
        return entityManager.createQuery(
                        "SELECT d FROM DraftAuthorEntity d " +
                                "WHERE d.author = :author",
                        DraftAuthorEntity.class
                )
                .setParameter("author", user)
                .getResultStream()
                .findFirst();
    }

    public void update(DraftAuthorEntity draftAuthor) {
        entityManager.merge(draftAuthor);
        entityManager.flush();
    }
}