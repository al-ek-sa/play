package org.example.repository.oldRepository;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@ApplicationScoped
public class IdempotencyRepository {

    @PersistenceContext
    private EntityManager entityManager;

    /**
     * Пытается зарегистрировать новый ключ идемпотентности.
     *
     * @return true, если ключ успешно зарегистрирован;
     *         false, если такая пара userId + key уже существует.
     */
    public boolean tryAcquire(
            UUID userId,
            UUID idempotencyKey,
            String requestHash
    ) {

        int inserted = entityManager.createNativeQuery("""
                INSERT INTO idempotency_records (
                    user_id,
                    idempotency_key,
                    request_hash
                )
                VALUES (
                    :userId,
                    :idempotencyKey,
                    :requestHash
                )
                ON CONFLICT (user_id, idempotency_key)
                DO NOTHING
                """)
                .setParameter("userId", userId)
                .setParameter("idempotencyKey", idempotencyKey)
                .setParameter("requestHash", requestHash)
                .executeUpdate();

        return inserted == 1;
    }

    /**
     * Получает ранее зарегистрированный запрос.
     */
    public Optional<IdempotencyRecord> find(
            UUID userId,
            UUID idempotencyKey
    ) {

        List<?> rows = entityManager.createNativeQuery("""
                SELECT
                    request_hash,
                    response_status,
                    response_body
                FROM idempotency_records
                WHERE user_id = :userId
                  AND idempotency_key = :idempotencyKey
                """)
                .setParameter("userId", userId)
                .setParameter("idempotencyKey", idempotencyKey)
                .getResultList();

        if (rows.isEmpty()) {
            return Optional.empty();
        }

        Object[] row = (Object[]) rows.get(0);

        String requestHash = (String) row[0];

        Integer responseStatus = row[1] == null
                ? null
                : ((Number) row[1]).intValue();

        String responseBody = (String) row[2];

        return Optional.of(
                new IdempotencyRecord(
                        requestHash,
                        responseStatus,
                        responseBody
                )
        );
    }

    /**
     * Сохраняет первоначальный HTTP-ответ.
     */
    public void complete(
            UUID userId,
            UUID idempotencyKey,
            int responseStatus,
            String responseBody
    ) {

        int updated = entityManager.createNativeQuery("""
                UPDATE idempotency_records
                SET
                    response_status = :responseStatus,
                    response_body = :responseBody,
                    completed_at = CURRENT_TIMESTAMP
                WHERE user_id = :userId
                  AND idempotency_key = :idempotencyKey
                """)
                .setParameter("responseStatus", responseStatus)
                .setParameter("responseBody", responseBody)
                .setParameter("userId", userId)
                .setParameter("idempotencyKey", idempotencyKey)
                .executeUpdate();

        if (updated != 1) {
            throw new IllegalStateException(
                    "Не удалось сохранить результат идемпотентности"
            );
        }
    }

    public record IdempotencyRecord(
            String requestHash,
            Integer responseStatus,
            String responseBody
    ) {}
}