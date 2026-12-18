package org.example.service.oldService;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;
import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVPrinter;
import org.example.entity.HitEntity;
import org.example.entity.UserEntity;
import org.example.repository.oldRepository.HitRepository;
import org.example.repository.oldRepository.UserRepository;
import org.example.status.UserStatus;
import org.example.websocket.HistoryNotificationService;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.UUID;
import java.util.stream.Stream;

@ApplicationScoped
public class HistoryHitService {

    @Inject
    private HitRepository hitRepository;

    @Inject
    private UserRepository userRepository;

    @Inject
    private HistoryNotificationService historyNotificationService;

    /**
     * Получение всей истории пользователя.
     */
    public Stream<HitEntity> findAll(UUID userId) {
        UserEntity user = checkUser(userId);

        return hitRepository.findAllByUser(user);
    }

    /**
     * Получение истории по версии области.
     */
    @Transactional
    public long findByVersion(
            int version,
            int offset,
            int limit,
            UUID userId,
            Writer writer
    ) throws IOException {

        checkUser(userId);

        try (Stream<HitEntity> hits =
                     hitRepository.findByVersion(userId, version, offset, limit)) {
            parseCsv(hits, writer);
        }

        return hitRepository.countByVersion(userId, version);
    }

    /**
     * Получение истории по результату с пагинацией.
     */
    @Transactional
    public long findByResult(
            boolean hit,
            int offset,
            int limit,
            UUID userId,
            Writer writer
    ) throws IOException {

        checkUser(userId);

        try (Stream<HitEntity> hits =
                     hitRepository.findByResult(userId, hit, offset, limit)) {
            parseCsv(hits, writer);
        }

        return hitRepository.countByResult(userId, hit);
    }

    /**
     * Получение истории за временной интервал с пагинацией.
     */
    @Transactional
    public long findByTime(
            LocalDateTime from,
            LocalDateTime to,
            int offset,
            int limit,
            UUID userId,
            Writer writer
    ) throws IOException {

        checkUser(userId);

        if (from == null || to == null) {
            throw new IllegalArgumentException(
                    "Временной интервал не может быть пустым"
            );
        }

        if (from.isAfter(to)) {
            throw new IllegalArgumentException(
                    "Начало интервала не может быть позже его окончания"
            );
        }

        ZoneId zone = ZoneId.systemDefault();

        Instant fromInstant = from.atZone(zone).toInstant();
        Instant toInstant = to.atZone(zone).toInstant();

        try (Stream<HitEntity> hits =
                     hitRepository.findByTime(
                             userId,
                             fromInstant,
                             toInstant,
                             offset,
                             limit
                     )) {

            parseCsv(hits, writer);
        }

        return hitRepository.countByTime(
                userId,
                fromInstant,
                toInstant
        );
    }

    @Transactional
    public void clear(UUID userId) {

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

        if (user.getRole() != UserStatus.USER && user.getRole() != UserStatus.ADMIN) {
            throw new SecurityException(
                    "Недостаточно прав для просмотра истории"
            );
        }

        if (!user.isEnabled()) {
            throw new SecurityException(
                    "Пользователь заблокирован"
            );
        }

        hitRepository.clear(user);
        historyNotificationService.notifyHistoryUpdated(userId);
    }

    /**
     * Проверка пользователя и его роли.
     */
    private UserEntity checkUser(UUID userId) {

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

        if (user.getRole() != UserStatus.USER && user.getRole() != UserStatus.ADMIN) {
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

    /**
     * Формирование CSV
     */
    private void parseCsv(
            Stream<HitEntity> hits,
            Writer writer
    ) throws IOException {

        CSVPrinter csvPrinter = new CSVPrinter(writer, CSVFormat.DEFAULT);

        csvPrinter.printRecord(
                "X",
                "Y",
                "R",
                "Result",
                "Created At",
                "Area Version",
                "Offset X",
                "Offset Y",
                "Rotation"
        );

        try {
            hits.forEach(hit -> {
                try {
                    csvPrinter.printRecord(
                            hit.getX(),
                            hit.getY(),
                            hit.getR(),
                            hit.isHit() ? "HIT" : "MISS",
                            hit.getCreatedAt(),
                            hit.getAreaVersion().getVersion(),
                            hit.getAreaVersion().getOffsetX(),
                            hit.getAreaVersion().getOffsetY(),
                            hit.getAreaVersion().getRotation()
                    );
                } catch (IOException e) {
                    throw new UncheckedIOException(e);
                }
            });

        } catch (UncheckedIOException e) {
            throw e.getCause();
        }

        csvPrinter.flush();
    }
}