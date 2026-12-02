package org.example.repository;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.example.entity.DraftEditorEntity;
import org.example.entity.UserEntity;

import java.util.Optional;

@ApplicationScoped
public class DraftEditorRepository {

    @PersistenceContext
    private EntityManager entityManager;

    public void save(DraftEditorEntity draftAuthor) {
        entityManager.persist(draftAuthor);
    }

    public Optional<DraftEditorEntity> getLastVersionByUser(UserEntity user) {
        return entityManager.createQuery(
                        "SELECT d FROM DraftEditorEntity d " +
                                "WHERE d.editor = :editor",
                        DraftEditorEntity.class
                )
                .setParameter("editor", user)
                .getResultStream()
                .findFirst();
    }

    public void update(DraftEditorEntity draftAuthor) {
        entityManager.merge(draftAuthor);
        entityManager.flush();
    }
}