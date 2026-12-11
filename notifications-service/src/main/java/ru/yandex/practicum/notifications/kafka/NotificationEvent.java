package ru.yandex.practicum.notifications.kafka;

import java.time.LocalDateTime;
import java.util.UUID;

/**
 * Событие уведомления, получаемое из Kafka.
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
