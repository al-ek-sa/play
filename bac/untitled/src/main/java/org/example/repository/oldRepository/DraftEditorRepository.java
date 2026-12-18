package org.example.repository.oldRepository;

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
        entityManager.flush();
    }

    public Optional<DraftEditorEntity> getLastVersionByUser(UserEntity user) {
        return entityManager.createQuery(
                        "SELECT d FROM DraftEditorEntity d " +
                                "WHERE d.editor = :editor",
                        DraftEditorEntity.class
                )
                .setParameter("editor", user)
                .setMaxResults(1)
                .getResultList()
                .stream()
                .findFirst();
    }

    public void update(DraftEditorEntity draftAuthor) {
        entityManager.merge(draftAuthor);
        entityManager.flush();
    }

    public int deleteForEditor(UserEntity editor) {
        return entityManager.createQuery(
                        "DELETE FROM DraftEditorEntity d WHERE d.editor = :editor"
                )
                .setParameter("editor", editor)
                .executeUpdate();
    }
}