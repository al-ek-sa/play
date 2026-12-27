package org.example.service.oldService;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import org.example.dto.oldDto.AreaDTO;
import org.example.entity.AreaVersionEntity;
import org.example.entity.UserEntity;
import org.example.repository.oldRepository.AreaVersionRepository;
import org.example.repository.oldRepository.DraftEditorRepository;
import org.example.repository.oldRepository.UserRepository;
import org.example.status.UserStatus;
import org.example.websocket.HistoryNotificationService;

import java.util.UUID;

@ApplicationScoped
public class AdminService {

    @Inject
    private AreaVersionRepository areaVersionRepository;

    @Inject
    private DraftEditorRepository draftEditorRepository;

    @Inject
    private UserRepository userRepository;

    @Inject
    private HistoryNotificationService historyNotificationService;

    @Transactional
    public AreaVersionEntity getCurrentArea(UUID userId) {
        findAdmin(userId);
        return areaVersionRepository.findActive();
    }

    @Transactional
    public int saveArea(AreaDTO areaDTO, UUID userId) {
        UserEntity admin = findAdmin(userId);

        areaVersionRepository.deactivateAll();

        int version = areaVersionRepository.nextVersion();

        AreaVersionEntity areaVersion = new AreaVersionEntity(
                version,
                areaDTO.offsetX(),
                areaDTO.offsetY(),
                areaDTO.rotation(),
                admin
        );

        areaVersionRepository.save(areaVersion);

        draftEditorRepository.deleteForEditor(admin);

        historyNotificationService.notifyHistoryUpdated(userId);

        return version;
    }

    @Transactional
    public void deleteArea(int version, UUID userId) {
        UserEntity admin = findAdmin(userId);

        AreaVersionEntity target = areaVersionRepository
                .findByVersionAndAuthor(version, admin);

        if (target == null) {
            throw new IllegalArgumentException("Версия области не найдена");
        }

        boolean wasActive = target.isActive();
        int deleted = areaVersionRepository.deleteByVersion(version, admin);

        if (deleted == 0) {
            throw new IllegalArgumentException("Версия области не найдена");
        }

        if (wasActive) {
            AreaVersionEntity latest = areaVersionRepository.findLatest();
            if (latest != null) {
                latest.setActive(true);
            }
        }

        historyNotificationService.notifyHistoryUpdated(userId);
    }

    private UserEntity findAdmin(UUID userId) {
        if (userId == null) {
            throw new IllegalArgumentException("ID обязательно к заполнению");
        }

        UserEntity user = userRepository.findById(userId);

        if (user == null) {
            throw new IllegalArgumentException("Пользователь не найден");
        }

        if (user.getRole() != UserStatus.ADMIN) {
            throw new SecurityException("Недостаточно прав");
        }

        if (!user.isEnabled()) {
            throw new SecurityException("Пользователь заблокирован");
        }

        return user;
    }
}
