package org.example.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import org.example.dto.AreaDTO;
import org.example.entity.AreaVersionEntity;
import org.example.entity.UserEntity;
import org.example.repository.AreaVersionRepository;
import org.example.repository.UserRepository;
import org.example.status.UserStatus;

import java.util.UUID;

/**
 * сервис только с действиями администратора
 */
@ApplicationScoped
public class AdminService {

    @Inject
    private AreaVersionRepository areaVersionRepository;

    @Inject
    private UserRepository userRepository;

    @Transactional
    public void saveArea(AreaDTO areaDTO, UUID userId) {

        UserEntity userEntity = findUser(userId);

        int version = areaVersionRepository.getLastVersion() + 1;

        AreaVersionEntity areaVersion = new AreaVersionEntity(
                version,
                areaDTO.offsetX(),
                areaDTO.offsetY(),
                areaDTO.rotation(),
                userEntity
        );

        areaVersionRepository.save(areaVersion);
    }

    /**
     * удаление версии определенного редактора с заданной версией
     * @param version
     * @param userId
     */
    public void deleteArea(int version, UUID userId) {
        UserEntity user = findUser(userId);

        areaVersionRepository.deleteByVersion(version, user);
    }

    private UserEntity findUser(UUID userId) {
        UserEntity userEntity = userRepository.findById(userId);

        if (userEntity == null) {
            throw new IllegalArgumentException("Пользователь не найден");
        }

        if (userEntity.getRole() != UserStatus.ADMIN) {
            throw new SecurityException("Недостаточно прав");
        }

        if (!userEntity.isEnabled()) {
            throw new IllegalArgumentException("Пользователь не авторизовался");
        }

        return userEntity;
    }
}