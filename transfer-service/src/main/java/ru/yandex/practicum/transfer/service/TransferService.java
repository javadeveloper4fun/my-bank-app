package ru.yandex.practicum.transfer.service;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import java.math.BigDecimal;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import ru.yandex.practicum.transfer.client.AccountsClient;
import ru.yandex.practicum.transfer.client.NotificationsClient;

/**
 * Сервис переводов.
 */
@Service
public class TransferService {

    private static final String CB = "accountsService";

    private final AccountsClient accountsClient;
    private final NotificationsClient notificationsClient;

    /**
     * Создает сервис переводов.
     *
     * @param accountsClient      клиент accounts-service
     * @param notificationsClient клиент notifications-service
     */
    public TransferService(AccountsClient accountsClient, NotificationsClient notificationsClient) {
        this.accountsClient = accountsClient;
        this.notificationsClient = notificationsClient;
    }

    /**
     * Выполняет перевод между пользователями.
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
        notificationsClient.notify(fromLogin, "TRANSFER", "Перевод " + amount + " пользователю " + toLogin);
        notificationsClient.notify(toLogin, "TRANSFER", "Получен перевод " + amount + " от " + fromLogin);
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
