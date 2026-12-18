package org.example.service.oldService;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import jakarta.transaction.Transactional;

import org.example.dto.oldDto.HitRequestDTO;
import org.example.exception.IdempotencyConflictException;
import org.example.repository.oldRepository.IdempotencyRepository;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

@ApplicationScoped
public class IdempotencyService {

    private static final ObjectMapper OBJECT_MAPPER =
            new ObjectMapper();

    private static final int SUCCESS_STATUS = 201;

    @Inject
    private IdempotencyRepository idempotencyRepository;

    @Inject
    private HitService hitService;

    @Inject
    private HitPackageService hitPackageService;

    /**
     * Выполняет одиночную проверку с поддержкой идемпотентности.
     */
    @Transactional
    public ExecutionResponse executeSingle(
            HitRequestDTO dto,
            UUID userId,
            UUID idempotencyKey
    ) {

        String requestHash = calculateSingleHash(dto);

        /*
         * Пытаемся зарегистрировать ключ.
         */
        boolean acquired = idempotencyRepository.tryAcquire(
                userId,
                idempotencyKey,
                requestHash
        );

        /*
         * Ключ уже существует.
         */
        if (!acquired) {
            return replayExisting(
                    userId,
                    idempotencyKey,
                    requestHash
            );
        }

        /*
         * Новый запрос.
         * Сохраняем попадание в той же транзакции.
         */
        HitService.HitResult result = hitService.hit(
                dto,
                userId,
                idempotencyKey,
                0
        );

        String responseBody = serialize(result);

        idempotencyRepository.complete(
                userId,
                idempotencyKey,
                SUCCESS_STATUS,
                responseBody
        );

        return new ExecutionResponse(
                SUCCESS_STATUS,
                responseBody,
                false
        );
    }

    /**
     * Выполняет пакетную проверку с поддержкой идемпотентности.
     */
    @Transactional
    public ExecutionResponse executeBatch(
            List<HitRequestDTO> requests,
            UUID userId,
            UUID idempotencyKey
    ) {

        String requestHash = calculateBatchHash(requests);

        boolean acquired = idempotencyRepository.tryAcquire(
                userId,
                idempotencyKey,
                requestHash
        );

        /*
         * Пакет с таким ключом уже обрабатывался.
         */
        if (!acquired) {
            return replayExisting(
                    userId,
                    idempotencyKey,
                    requestHash
            );
        }

        /*
         * Сохраняем все точки.
         */
        hitPackageService.save(
                requests,
                userId,
                idempotencyKey,
                0
        );

        BatchResponse result = new BatchResponse(
                true,
                requests.size(),
                "Пакет успешно обработан"
        );

        String responseBody = serialize(result);

        idempotencyRepository.complete(
                userId,
                idempotencyKey,
                SUCCESS_STATUS,
                responseBody
        );

        return new ExecutionResponse(
                SUCCESS_STATUS,
                responseBody,
                false
        );
    }

    /**
     * Обрабатывает повторный запрос.
     */
    private ExecutionResponse replayExisting(
            UUID userId,
            UUID idempotencyKey,
            String requestHash
    ) {

        IdempotencyRepository.IdempotencyRecord record =
                idempotencyRepository.find(
                        userId,
                        idempotencyKey
                ).orElseThrow(() ->
                        new IllegalStateException(
                                "Запись идемпотентности не найдена"
                        )
                );

        /*
         * Проверяем, что тело повторного запроса совпадает
         * с телом первоначального запроса.
         */
        if (!MessageDigest.isEqual(
                record.requestHash().getBytes(StandardCharsets.UTF_8),
                requestHash.getBytes(StandardCharsets.UTF_8)
        )) {

            throw new IdempotencyConflictException(
                    "Idempotency-Key уже использован для другого запроса"
            );
        }

        /*
         * Запись существует, но ответ ещё не сформирован.
         * При штатной работе это невозможно, поскольку регистрация
         * и сохранение ответа происходят в одной транзакции.
         */
        if (record.responseStatus() == null
                || record.responseBody() == null) {

            throw new IllegalStateException(
                    "Результат предыдущего запроса ещё не сохранён"
            );
        }

        /*
         * Возвращаем первоначальный ответ без повторного выполнения.
         */
        return new ExecutionResponse(
                record.responseStatus(),
                record.responseBody(),
                true
        );
    }

    /**
     * Формирует каноническое представление одиночного запроса.
     */
    private String calculateSingleHash(HitRequestDTO dto) {

        String canonical = """
                SINGLE
                x=%s
                y=%s
                r=%s
                """.formatted(
                normalize(dto.x()),
                normalize(dto.y()),
                normalize(dto.r())
        );

        return sha256(canonical);
    }

    /**
     * Формирует каноническое представление пакетного запроса.
     *
     * Порядок точек учитывается.
     */
    private String calculateBatchHash(
            List<HitRequestDTO> requests
    ) {

        StringBuilder canonical = new StringBuilder();

        canonical.append("BATCH\n");
        canonical.append("size=")
                .append(requests.size())
                .append('\n');

        for (int i = 0; i < requests.size(); i++) {

            HitRequestDTO dto = requests.get(i);

            canonical.append("index=")
                    .append(i)
                    .append('\n');

            canonical.append("x=")
                    .append(normalize(dto.x()))
                    .append('\n');

            canonical.append("y=")
                    .append(normalize(dto.y()))
                    .append('\n');

            canonical.append("r=")
                    .append(normalize(dto.r()))
                    .append('\n');
        }

        return sha256(canonical.toString());
    }

    /**
     * Нормализует BigDecimal.
     *
     * Например, 1.0 и 1.00 будут иметь одинаковое представление.
     */
    private String normalize(BigDecimal value) {

        if (value == null) {
            return "null";
        }

        return value.stripTrailingZeros().toPlainString();
    }

    /**
     * Вычисляет SHA-256.
     */
    private String sha256(String value) {

        try {
            MessageDigest digest =
                    MessageDigest.getInstance("SHA-256");

            byte[] hash = digest.digest(
                    value.getBytes(StandardCharsets.UTF_8)
            );

            return HexFormat.of().formatHex(hash);

        } catch (NoSuchAlgorithmException e) {

            throw new IllegalStateException(
                    "SHA-256 недоступен",
                    e
            );
        }
    }

    /**
     * Сериализует HTTP-ответ в JSON.
     */
    private String serialize(Object value) {

        try {
            return OBJECT_MAPPER.writeValueAsString(value);

        } catch (JsonProcessingException e) {

            throw new IllegalStateException(
                    "Не удалось сериализовать HTTP-ответ",
                    e
            );
        }
    }

    /**
     * Результат выполнения операции.
     */
    public record ExecutionResponse(
            int status,
            String body,
            boolean replayed
    ) {}

    /**
     * Формат ответа пакетной проверки.
     * Сохраняет прежнюю структуру JSON.
     */
    public record BatchResponse(
            boolean success,
            int processed,
            String message
    ) {}
}