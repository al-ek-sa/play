package org.example.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.persistence.OptimisticLockException;
import jakarta.transaction.Transactional;

import org.example.dto.DraftUserDTO;
import org.example.entity.DraftUserEntity;
import org.example.entity.UserEntity;
import org.example.repository.DraftUserRepository;
import org.example.repository.UserRepository;
import org.example.status.UserStatus;

import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
public class DraftUserService {

    @Inject
    private DraftUserRepository draftUserRepository;

    @Inject
    private UserRepository userRepository;

    /**
     * Создаёт черновик при первом вводе данных пользователя.
     */
    @Transactional
    public Long saveUserDraft(DraftUserDTO draftUserDTO, UUID userId) {

        UserEntity user = findUser(userId);

        Optional<DraftUserEntity> existingDraft =
                draftUserRepository.getLastVersionByUser(user);

        if (existingDraft.isPresent()) {
            throw new IllegalStateException(
                    "Черновик пользователя уже существует"
            );
        }

        DraftUserEntity draftUser = new DraftUserEntity(
                draftUserDTO.x(),
                draftUserDTO.y(),
                draftUserDTO.r(),
                user
        );

        draftUserRepository.save(draftUser);

        return draftUser.getVersion();
    }

    /**
     * Обновляет существующий черновик.
     * Проверяет версию, полученную от клиента.
     */
    @Transactional
    public Long updateUserDraft(DraftUserDTO draftUserDTO, UUID userId) {

        UserEntity user = findUser(userId);

        DraftUserEntity draftUser = draftUserRepository
                .getLastVersionByUser(user)
                .orElseThrow(() -> new IllegalStateException(
                        "Черновик пользователя не найден"
                ));

        if ((draftUserDTO.lastVersion() == null) || (draftUser.getVersion() != draftUserDTO.lastVersion())) {

            throw new OptimisticLockException(
                    "Черновик был изменён в другой вкладке. "
                            + "Обновите данные перед сохранением."
            );
        }

        draftUser.setX(draftUserDTO.x());
        draftUser.setY(draftUserDTO.y());
        draftUser.setR(draftUserDTO.r());

        draftUserRepository.flush();

        return draftUser.getVersion();
    }

    private UserEntity findUser(UUID userId) {

        UserEntity user = userRepository.findById(userId);

        if (user == null || !user.isEnabled()) {
            throw new IllegalStateException(
                    "Пользователь не найден или отключён"
            );
        }

        if (user.getRole() != UserStatus.USER) {
            throw new SecurityException(
                    "У пользователя нет прав на редактирование этого черновика"
            );
        }

        return user;
    }
}
