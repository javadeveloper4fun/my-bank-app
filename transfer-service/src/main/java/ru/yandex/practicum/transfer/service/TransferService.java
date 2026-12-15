package ru.yandex.practicum.transfer.service;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import ru.yandex.practicum.transfer.client.AccountsClient;
import ru.yandex.practicum.transfer.domain.OutboxEvent;
import ru.yandex.practicum.transfer.repository.OutboxRepository;

/**
 * Сервис переводов между счетами.
 */
@Service
public class TransferService {

    private static final Logger LOG = LoggerFactory.getLogger(TransferService.class);
    private static final String CB = "accountsService";

    private final AccountsClient accountsClient;
    private final OutboxRepository outboxRepository;

    /**
     * Создает сервис переводов.
     *
     * @param accountsClient   клиент accounts-service
     * @param outboxRepository репозиторий событий outbox
     */
    public TransferService(AccountsClient accountsClient, OutboxRepository outboxRepository) {
        this.accountsClient = accountsClient;
        this.outboxRepository = outboxRepository;
    }

    /**
     * Переводит средства между счетами разных пользователей.
     * Денежная операция подтверждается независимо от доставки уведомлений:
     * сбой сохранения в outbox или недоступность Kafka не откатывают перевод
     * и не возвращают ошибку клиенту.
     *
     * @param fromLogin логин отправителя
     * @param toLogin   логин получателя
     * @param amount    сумма перевода
     */
    @CircuitBreaker(name = CB, fallbackMethod = "fallback")
    public void transfer(String fromLogin, String toLogin, BigDecimal amount) {
        if (fromLogin.equals(toLogin)) {
            throw new IllegalArgumentException("Нельзя переводить средства самому себе");
        }
        accountsClient.transfer(fromLogin, toLogin, amount);
        trySaveOutboxEvents(fromLogin, toLogin, amount);
    }

    /**
     * Fallback при ошибке доступности accounts-service.
     *
     * @param fromLogin логин отправителя
     * @param toLogin   логин получателя
     * @param amount    сумма перевода
     * @param ex        исключение
     */
    public void fallback(String fromLogin, String toLogin, BigDecimal amount, Throwable ex) {
        if (ex instanceof WebClientResponseException response && response.getStatusCode().is4xxClientError()) {
            throw response;
        }
        if (ex instanceof IllegalArgumentException) {
            throw (IllegalArgumentException) ex;
        }
        throw new IllegalStateException("Сервис временно недоступен", ex);
    }

    private void trySaveOutboxEvents(String fromLogin, String toLogin, BigDecimal amount) {
        try {
            LocalDateTime now = LocalDateTime.now();

            OutboxEvent eventFrom = new OutboxEvent();
            eventFrom.setEventId(UUID.randomUUID().toString());
            eventFrom.setLogin(fromLogin);
            eventFrom.setEventType("TRANSFER");
            eventFrom.setMessage("Перевод " + amount + " пользователю " + toLogin);
            eventFrom.setSent(false);
            eventFrom.setCreatedAt(now);

            OutboxEvent eventTo = new OutboxEvent();
            eventTo.setEventId(UUID.randomUUID().toString());
            eventTo.setLogin(toLogin);
            eventTo.setEventType("TRANSFER");
            eventTo.setMessage("Получен перевод " + amount + " от " + fromLogin);
            eventTo.setSent(false);
            eventTo.setCreatedAt(now);

            outboxRepository.saveAll(List.of(eventFrom, eventTo));
        } catch (Exception ex) {
            LOG.warn("Перевод {} -> {} на сумму {} выполнен, но не удалось сохранить события в outbox: {}",
                    fromLogin, toLogin, amount, ex.getMessage());
        }
    }
}
