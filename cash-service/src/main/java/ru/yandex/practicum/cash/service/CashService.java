package ru.yandex.practicum.cash.service;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import ru.yandex.practicum.cash.client.AccountsClient;
import ru.yandex.practicum.cash.domain.OutboxEvent;
import ru.yandex.practicum.cash.repository.OutboxRepository;

/**
 * Сервис операций с наличными.
 */
@Service
public class CashService {

    private static final Logger LOG = LoggerFactory.getLogger(CashService.class);
    private static final String CB = "accountsService";

    private final AccountsClient accountsClient;
    private final OutboxRepository outboxRepository;

    /**
     * Создает сервис наличных операций.
     *
     * @param accountsClient   клиент accounts-service
     * @param outboxRepository репозиторий событий outbox
     */
    public CashService(AccountsClient accountsClient, OutboxRepository outboxRepository) {
        this.accountsClient = accountsClient;
        this.outboxRepository = outboxRepository;
    }

    /**
     * Пополняет счёт пользователя. Денежная операция подтверждается независимо
     * от доставки уведомления: сбой сохранения в outbox или недоступность Kafka
     * не откатывают пополнение баланса и не возвращают ошибку клиенту.
     *
     * @param login  логин пользователя
     * @param amount сумма
     * @return новый баланс
     */
    @CircuitBreaker(name = CB, fallbackMethod = "fallbackBalance")
    public BigDecimal deposit(String login, BigDecimal amount) {
        BigDecimal balance = accountsClient.deposit(login, amount);
        trySaveOutboxEvent(login, "DEPOSIT", "Пополнение на сумму " + amount);
        return balance;
    }

    /**
     * Снимает средства со счёта. Денежная операция подтверждается независимо
     * от доставки уведомления: сбой сохранения в outbox или недоступность Kafka
     * не откатывают снятие и не возвращают ошибку клиенту.
     *
     * @param login  логин пользователя
     * @param amount сумма
     * @return новый баланс
     */
    @CircuitBreaker(name = CB, fallbackMethod = "fallbackBalance")
    public BigDecimal withdraw(String login, BigDecimal amount) {
        BigDecimal balance = accountsClient.withdraw(login, amount);
        trySaveOutboxEvent(login, "WITHDRAW", "Снятие на сумму " + amount);
        return balance;
    }

    /**
     * Fallback при ошибке вызова accounts-service.
     *
     * @param login  логин пользователя
     * @param amount сумма
     * @param ex     ошибка
     * @return не возвращается, всегда выбрасывает исключение
     */
    public BigDecimal fallbackBalance(String login, BigDecimal amount, Throwable ex) {
        if (ex instanceof WebClientResponseException response && response.getStatusCode().is4xxClientError()) {
            throw response;
        }
        throw new IllegalStateException("Сервис временно недоступен", ex);
    }

    private void trySaveOutboxEvent(String login, String eventType, String message) {
        try {
            OutboxEvent event = new OutboxEvent();
            event.setEventId(UUID.randomUUID().toString());
            event.setLogin(login);
            event.setEventType(eventType);
            event.setMessage(message);
            event.setSent(false);
            event.setCreatedAt(LocalDateTime.now());
            outboxRepository.save(event);
        } catch (Exception ex) {
            LOG.warn("Денежная операция выполнена, но не удалось сохранить событие {} в outbox для login={}: {}",
                    eventType, login, ex.getMessage());
        }
    }
}
