package ru.yandex.practicum.notifications.kafka;

import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;
import ru.yandex.practicum.notifications.dto.NotificationRequest;
import ru.yandex.practicum.notifications.service.NotificationService;

/**
 * Консьюмер событий уведомлений из топика Kafka {@code bank.notifications}.
 * Принимает десериализованное событие {@link NotificationEvent} и сохраняет в БД.
 * Подтверждает оффсет только после успешного сохранения (семантика at-least-once).
 */
@Component
public class NotificationEventListener {

    private final NotificationService notificationService;

    /**
     * Создает консьюмер событий уведомлений.
     *
     * @param notificationService сервис сохранения уведомлений
     */
    public NotificationEventListener(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    /**
     * Обрабатывает событие уведомления из Kafka.
     * Сохраняет уведомление в БД и только потом подтверждает оффсет (acknowledge).
     *
     * @param event событие уведомления из топика
     * @param ack   подтверждение оффсета Kafka
     */
    @KafkaListener(topics = "${app.kafka.notifications-topic:bank.notifications}")
    public void onNotification(NotificationEvent event, Acknowledgment ack) {
        NotificationRequest request = new NotificationRequest(
                event.eventId(),
                event.login(),
                event.eventType(),
                event.message()
        );
        notificationService.save(request);
        ack.acknowledge();
    }
}
