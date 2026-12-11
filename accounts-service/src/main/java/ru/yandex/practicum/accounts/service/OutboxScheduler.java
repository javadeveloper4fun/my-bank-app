package ru.yandex.practicum.accounts.service;

import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import ru.yandex.practicum.accounts.domain.OutboxEvent;
import ru.yandex.practicum.accounts.kafka.NotificationEvent;
import ru.yandex.practicum.accounts.kafka.NotificationEventProducer;
import ru.yandex.practicum.accounts.repository.OutboxRepository;

/**
 * Планировщик отправки событий из outbox в топик Kafka {@code bank.notifications}.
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
     * @param outboxRepository       репозиторий событий outbox
     * @param notificationEventProducer продюсер событий уведомлений в Kafka
     */
    public OutboxScheduler(OutboxRepository outboxRepository,
                           NotificationEventProducer notificationEventProducer) {
        this.outboxRepository = outboxRepository;
        this.notificationEventProducer = notificationEventProducer;
    }

    /**
     * Отправляет неотправленные события outbox в Kafka.
     * Событие из outbox помечается {@code sent=true} только после успешной отправки в Kafka.
     * Выполняется раз в 3 секунды.
     */
    @Scheduled(fixedDelay = FIXED_DELAY_MS)
    public void sendOutboxEvents() {
        List<OutboxEvent> events = outboxRepository.findBySentFalseOrderByIdAsc();
        for (OutboxEvent event : events) {
            try {
                NotificationEvent notificationEvent = new NotificationEvent(
                        null,
                        event.getEventType(),
                        event.getLogin(),
                        event.getMessage(),
                        "accounts-service",
                        event.getCreatedAt()
                );
                notificationEventProducer.send(notificationEvent);

                event.setSent(true);
                outboxRepository.save(event);
            } catch (Exception ex) {
                LOG.warn("Не удалось отправить событие outbox id={}: {}", event.getId(), ex.getMessage());
            }
        }
    }
}
