package ru.yandex.practicum.transfer.service;

import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import ru.yandex.practicum.transfer.domain.OutboxEvent;
import ru.yandex.practicum.transfer.kafka.NotificationEvent;
import ru.yandex.practicum.transfer.kafka.NotificationEventProducer;
import ru.yandex.practicum.transfer.repository.OutboxRepository;

/**
 * Планировщик отправки событий из Transactional Outbox.
 */
@Component
public class OutboxScheduler {

    private static final Logger LOG = LoggerFactory.getLogger(OutboxScheduler.class);

    private static final int FIXED_DELAY_MS = 3000;

    private final OutboxRepository outboxRepository;
    private final NotificationEventProducer notificationEventProducer;

    /**
     * Создает планировщик outbox.
     *
     * @param outboxRepository          репозиторий событий outbox
     * @param notificationEventProducer продюсер событий в Kafka
     */
    public OutboxScheduler(OutboxRepository outboxRepository,
                           NotificationEventProducer notificationEventProducer) {
        this.outboxRepository = outboxRepository;
        this.notificationEventProducer = notificationEventProducer;
    }

    /**
     * Отправляет неотправленные события в Kafka.
     * При успешной отправке событие помечается статусом sent=true.
     */
    @Scheduled(fixedDelay = FIXED_DELAY_MS)
    public void sendOutboxEvents() {
        List<OutboxEvent> events = outboxRepository.findBySentFalseOrderByIdAsc();
        for (OutboxEvent event : events) {
            try {
                NotificationEvent notificationEvent = new NotificationEvent(
                        event.getEventId(),
                        event.getEventType(),
                        event.getLogin(),
                        event.getMessage(),
                        "transfer-service",
                        event.getCreatedAt()
                );
                notificationEventProducer.send(notificationEvent);

                event.setSent(true);
                outboxRepository.save(event);
            } catch (Exception ex) {
                LOG.warn("Не удалось отправить событие id={}: {}", event.getId(), ex.getMessage());
            }
        }
    }
}
