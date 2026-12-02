package org.example.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.OptimisticLockException;
import jakarta.transaction.Transactional;
import org.example.dto.DraftEditorDTO;
import org.example.entity.DraftAuthorEntity;
import org.example.entity.UserEntity;
import org.example.repository.DraftRepository;
import org.example.repository.UserRepository;
import org.example.status.UserStatus;

import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
public class DraftEditorService {

    @Inject
    private DraftRepository draftRepository;

    @Inject
    private UserRepository userRepository;

    @Transactional
    public long saveOrUpdate(
            DraftEditorDTO draftDTO,
            UUID userId,
            Long expectedVersion
    ) {
        UserEntity user = findAuthor(userId);

        Optional<DraftAuthorEntity> existing =
                draftRepository.getLastVersionByUser(user);

        if (existing.isEmpty()) {

            if (expectedVersion != null) {
                throw new OptimisticLockException(
                        "Черновик больше не существует"
                );
            }

            DraftAuthorEntity draft = new DraftAuthorEntity(
                    draftDTO.offsetX(),
                    draftDTO.offsetY(),
                    draftDTO.rotation(),
                    user
            );

            draftRepository.save(draft);

            return draft.getVersion();
        }

        DraftAuthorEntity draft = existing.get();

        if (expectedVersion == null ||
                draft.getVersion() != expectedVersion) {

            throw new OptimisticLockException(
                    "Черновик был изменён в другой вкладке. " +
                            "Ваши изменения не сохранены."
            );
        }

        draft.setOffsetX(draftDTO.offsetX());
        draft.setOffsetY(draftDTO.offsetY());
        draft.setRotation(draftDTO.rotation());

        draftRepository.update(draft);

        return draft.getVersion();
    }

    @Transactional
    public Optional<DraftAuthorEntity> getDraft(UUID userId) {
        UserEntity user = findAuthor(userId);

        return draftRepository.getLastVersionByUser(user);
    }

    private UserEntity findAuthor(UUID userId) {
        UserEntity user = userRepository.findById(userId);

        if (user == null) {
            throw new IllegalArgumentException(
                    "Пользователь не найден"
            );
        }

        if (user.getRole() != UserStatus.ADMIN) {
            throw new SecurityException(
                    "Только автор может редактировать черновик"
            );
        }

        if (!user.isEnabled()) {
            throw new SecurityException(
                    "Пользователь заблокирован"
            );
        }

        return user;
    }
}