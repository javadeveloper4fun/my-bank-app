package ru.yandex.practicum.transfer.service;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import java.math.BigDecimal;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import ru.yandex.practicum.transfer.client.AccountsClient;
import ru.yandex.practicum.transfer.kafka.NotificationEvent;
import ru.yandex.practicum.transfer.kafka.NotificationEventProducer;

/**
 * Сервис переводов.
 */
@Service
public class TransferService {

    private static final String CB = "accountsService";

    private final AccountsClient accountsClient;
    private final NotificationEventProducer notificationEventProducer;

    /**
     * Создает сервис переводов.
     *
     * @param accountsClient         клиент accounts-service
     * @param notificationEventProducer продюсер событий уведомлений в Kafka
     */
    public TransferService(AccountsClient accountsClient,
                           NotificationEventProducer notificationEventProducer) {
        this.accountsClient = accountsClient;
        this.notificationEventProducer = notificationEventProducer;
    }

    /**
     * Выполняет перевод между пользователями. После успешного перевода публикует
     * два события в Kafka: отправителю и получателю.
     *
     * @param fromLogin логин отправителя
     * @param toLogin   логин получателя
     * @param amount    сумма
     */
    @CircuitBreaker(name = CB, fallbackMethod = "fallback")
    public void transfer(String fromLogin, String toLogin, BigDecimal amount) {
        if (fromLogin.equals(toLogin)) {
            throw new IllegalArgumentException("Нельзя переводить средства самому себе");
        }
        accountsClient.transfer(fromLogin, toLogin, amount);

        notificationEventProducer.send(new NotificationEvent(
                null,
                "TRANSFER",
                fromLogin,
                "Перевод " + amount + " пользователю " + toLogin,
                "transfer-service",
                null
        ));
        notificationEventProducer.send(new NotificationEvent(
                null,
                "TRANSFER",
                toLogin,
                "Получен перевод " + amount + " от " + fromLogin,
                "transfer-service",
                null
        ));
    }

    /**
     * Fallback для недоступного accounts-service.
     *
     * @param fromLogin логин отправителя
     * @param toLogin   логин получателя
     * @param amount    сумма
     * @param ex        ошибка
     */
    public void fallback(String fromLogin, String toLogin, BigDecimal amount, Throwable ex) {
        if (ex instanceof WebClientResponseException response && response.getStatusCode().is4xxClientError()) {
            throw response;
        }
        if (ex instanceof IllegalArgumentException) {
            throw (IllegalArgumentException) ex;
        }
        throw new IllegalStateException("Сервис счетов временно недоступен", ex);
    }
}
