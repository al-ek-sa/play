package org.example.service.oldService;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.OptimisticLockException;
import jakarta.transaction.Transactional;

import org.example.dto.oldDto.DraftUserDTO;
import org.example.entity.DraftUserEntity;
import org.example.entity.UserEntity;
import org.example.repository.oldRepository.DraftUserRepository;
import org.example.repository.oldRepository.UserRepository;
import org.example.status.UserStatus;

import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
public class DraftUserService {

    @Inject
    private DraftUserRepository draftRepository;

    @Inject
    private UserRepository userRepository;

    @Transactional
    public long saveOrUpdate(
            DraftUserDTO draftDTO,
            UUID userId,
            Long expectedVersion
    ) {
        UserEntity user = findUser(userId);

        Optional<DraftUserEntity> existing =
                draftRepository.getLastVersionByUser(user);

        if (existing.isEmpty()) {

            if (expectedVersion != null) {
                throw new OptimisticLockException(
                        "Черновик больше не существует"
                );
            }

            DraftUserEntity draft = new DraftUserEntity(
                    draftDTO.x(),
                    draftDTO.y(),
                    draftDTO.r(),
                    user
            );

            draftRepository.save(draft);

            return draft.getVersion();
        }

        DraftUserEntity draft = existing.get();

        if (expectedVersion == null ||
                draft.getVersion() != expectedVersion.longValue()) {

            throw new OptimisticLockException(
                    "Черновик был изменён в другой вкладке. " +
                            "Ваши изменения не сохранены."
            );
        }

        draft.setX(draftDTO.x());
        draft.setY(draftDTO.y());
        draft.setR(draftDTO.r());

        draftRepository.update(draft);

        return draft.getVersion();
    }

    @Transactional
    public Optional<DraftUserEntity> getDraft(UUID userId) {
        UserEntity user = findUser(userId);

        return draftRepository.getLastVersionByUser(user);
    }

    private UserEntity findUser(UUID userId) {
        UserEntity user = userRepository.findById(userId);

        if (user == null) {
            throw new IllegalArgumentException(
                    "Пользователь не найден"
            );
        }

        if (user.getRole() != UserStatus.USER) {
            throw new SecurityException(
                    "Только пользователь может редактировать свой черновик"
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