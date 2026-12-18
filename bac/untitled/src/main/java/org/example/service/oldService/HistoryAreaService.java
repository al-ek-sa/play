package org.example.service.oldService;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import org.example.entity.AreaVersionEntity;
import org.example.entity.UserEntity;
import org.example.repository.oldRepository.AreaVersionRepository;
import org.example.repository.oldRepository.UserRepository;
import org.example.status.UserStatus;

import java.util.List;
import java.util.UUID;

@ApplicationScoped
public class HistoryAreaService {

    @Inject
    private AreaVersionRepository areaVersionRepository;

    @Inject
    private UserRepository userRepository;

    @Transactional
    public List<AreaVersionEntity> findAllByUser(UUID userId) {
        UserEntity user = findAdmin(userId);
        return areaVersionRepository.findAllByAuthor(user);
    }

    private UserEntity findAdmin(UUID userId) {
        if (userId == null) {
            throw new IllegalArgumentException("User ID must not be null");
        }

        UserEntity user = userRepository.findById(userId);

        if (user == null) {
            throw new IllegalArgumentException("Пользователь не найден");
        }

        if (user.getRole() != UserStatus.ADMIN) {
            throw new SecurityException("Недостаточно прав для просмотра истории");
        }

        if (!user.isEnabled()) {
            throw new SecurityException("Пользователь заблокирован");
        }

        return user;
    }
}
