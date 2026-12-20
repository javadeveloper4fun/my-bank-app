package ru.yandex.practicum.notifications.kafka;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;
import ru.yandex.practicum.notifications.dto.NotificationRequest;
import ru.yandex.practicum.notifications.service.NotificationService;

/**
 * Потребитель событий уведомлений из топика Kafka {@code bank.notifications}.
 * Принимает сериализованное событие {@link NotificationEvent} и сохраняет в БД.
 * Подтверждает offset только после успешного сохранения (семантика at-least-once).
 */
@Component
public class NotificationEventListener {

    private static final Logger LOG = LoggerFactory.getLogger(NotificationEventListener.class);

    private final NotificationService notificationService;

    /**
     * Создаёт потребитель событий уведомлений.
     *
     * @param notificationService сервис сохранения уведомлений
     */
    public NotificationEventListener(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    /**
     * Обрабатывает событие уведомления из Kafka.
     * Сохраняет уведомление в БД и только потом подтверждает offset (acknowledge).
     *
     * @param event событие уведомления из топика
     * @param ack   подтверждение offset Kafka
     */
    @KafkaListener(topics = "${app.kafka.notifications-topic:bank.notifications}")
    public void onNotification(NotificationEvent event, Acknowledgment ack) {
        LOG.debug("Получено событие из Kafka: eventId={}, login={}, type={}",
                event.eventId(), event.login(), event.eventType());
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
