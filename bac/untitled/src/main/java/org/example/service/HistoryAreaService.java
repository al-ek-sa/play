package org.example.service;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import org.example.entity.AreaVersionEntity;
import org.example.entity.UserEntity;
import org.example.repository.AreaVersionRepository;
import org.example.repository.UserRepository;
import org.example.status.UserStatus;

import java.util.UUID;
import java.util.stream.Stream;

@ApplicationScoped
public class HistoryAreaService {
    @Inject
    private AreaVersionRepository areaVersionRepository;

    @Inject
    private UserRepository userRepository;

    @Transactional
    public Stream<AreaVersionEntity> findAllByUser(UUID userId) {
        UserEntity user = findUser(userId);

        return areaVersionRepository.findAllByAuthor(user);
    }

    @Transactional
    public void clear(UUID userId) {
        UserEntity user = findUser(userId);

        areaVersionRepository.clear(user);
    }

    private UserEntity findUser(UUID userId) {
        if (userId == null) {
            throw new IllegalArgumentException(
                    "User ID must not be null"
            );
        }

        UserEntity user = userRepository.findById(userId);

        if (user == null) {
            throw new IllegalArgumentException(
                    "Пользователь не найден"
            );
        }

        if (user.getRole() != UserStatus.ADMIN) {
            throw new SecurityException(
                    "Недостаточно прав для просмотра истории"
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
