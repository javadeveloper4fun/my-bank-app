package ru.yandex.practicum.accounts.service;

import io.micrometer.core.instrument.MeterRegistry;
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
    private static final String METRIC_NOTIFICATION_FAILED = "bank.notification.failed";

    private final OutboxRepository outboxRepository;
    private final NotificationEventProducer notificationEventProducer;
    private final MeterRegistry meterRegistry;

    /**
     * Создаёт планировщик outbox.
     *
     * @param outboxRepository          репозиторий событий outbox
     * @param notificationEventProducer продюсер событий уведомлений в Kafka
     * @param meterRegistry             реестр метрик Micrometer
     */
    public OutboxScheduler(OutboxRepository outboxRepository,
                           NotificationEventProducer notificationEventProducer,
                           MeterRegistry meterRegistry) {
        this.outboxRepository = outboxRepository;
        this.notificationEventProducer = notificationEventProducer;
        this.meterRegistry = meterRegistry;
    }

    /**
     * Отправляет неотправленные события outbox в Kafka.
     * Событие помечается {@code sent=true} только после успешной отправки в Kafka.
     */
    @Scheduled(fixedDelay = FIXED_DELAY_MS)
    public void sendOutboxEvents() {
        List<OutboxEvent> events = outboxRepository.findBySentFalseOrderByIdAsc();
        for (OutboxEvent event : events) {
            try {
                LOG.debug("Отправка события outbox: id={}, eventId={}, login={}, type={}",
                        event.getId(), event.getEventId(), event.getLogin(), event.getEventType());
                NotificationEvent notificationEvent = new NotificationEvent(
                        event.getEventId(),
                        event.getEventType(),
                        event.getLogin(),
                        event.getMessage(),
                        "accounts-service",
                        event.getCreatedAt()
                );
                notificationEventProducer.send(notificationEvent);

                event.setSent(true);
                outboxRepository.save(event);
                LOG.info("Событие outbox отправлено в Kafka: id={}, eventId={}, login={}",
                        event.getId(), event.getEventId(), event.getLogin());
            } catch (Exception ex) {
                String login = event.getLogin() != null ? event.getLogin() : "unknown";
                meterRegistry.counter(METRIC_NOTIFICATION_FAILED, "login", login).increment();
                LOG.error("Не удалось отправить событие outbox id={}, eventId={}, login={}: {}",
                        event.getId(), event.getEventId(), login, ex.getMessage(), ex);
            }
        }
    }
}
