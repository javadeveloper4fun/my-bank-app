package ru.yandex.practicum.accounts.service;

import java.time.LocalDateTime;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import ru.yandex.practicum.accounts.domain.OutboxEvent;
import ru.yandex.practicum.accounts.repository.OutboxRepository;

/**
 * Планировщик отправки событий из outbox в notifications-service.
 */
@Component
public class OutboxScheduler {

    private static final Logger LOG = LoggerFactory.getLogger(OutboxScheduler.class);

    private static final int FIXED_DELAY_MS = 3000;

    private final OutboxRepository outboxRepository;
    private final WebClient webClient;

    /**
     * Создает планировщик outbox.
     *
     * @param outboxRepository репозиторий событий outbox
     * @param webClientBuilder builder WebClient с балансировкой нагрузки
     */
    public OutboxScheduler(OutboxRepository outboxRepository,
                           WebClient.Builder webClientBuilder) {
        this.outboxRepository = outboxRepository;
        this.webClient = webClientBuilder.build();
    }

    /**
     * Отправляет неотправленные события outbox в notifications-service.
     * Выполняется раз в 3 секунды.
     */
    @Scheduled(fixedDelay = FIXED_DELAY_MS)
    public void sendOutboxEvents() {
        List<OutboxEvent> events = outboxRepository.findBySentFalseOrderByIdAsc();
        for (OutboxEvent event : events) {
            try {
                webClient.post()
                        .uri("http://notifications-service/api/notifications")
                        .bodyValue("""
                                {
                                  "login": "%s",
                                  "eventType": "%s",
                                  "message": "%s"
                                }
                                """.formatted(event.getLogin(), event.getEventType(), event.getMessage()))
                        .retrieve()
                        .toBodilessEntity()
                        .block();

                event.setSent(true);
                event.setCreatedAt(LocalDateTime.now());
                outboxRepository.save(event);
            } catch (Exception ex) {
                LOG.warn("Не удалось отправить событие outbox id={}: {}", event.getId(), ex.getMessage());
            }
        }
    }
}
