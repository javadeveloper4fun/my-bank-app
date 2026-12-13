package ru.yandex.practicum.notifications.kafka;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Событие уведомления, отправляемое в Kafka.
 *
 * @param eventId   идентификатор события
 * @param eventType тип события
 * @param login      логин пользователя
 * @param message    текст уведомления
 * @param source     источник события
 * @param createdAt время создания события
 */
public record NotificationEvent(
        String eventId,
        String eventType,
        String login,
        String message,
        String source,
        LocalDateTime createdAt
) {
    public NotificationEvent {
        eventId = eventId == null ? UUID.randomUUID().toString() : eventId;
        createdAt = createdAt == null ? LocalDateTime.now() : createdAt;
    }
}
