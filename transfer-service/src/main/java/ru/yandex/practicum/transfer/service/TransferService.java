package ru.yandex.practicum.transfer.service;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import java.math.BigDecimal;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import ru.yandex.practicum.transfer.client.AccountsClient;

/**
 * Сервис переводов между счетами.
 */
@Service
public class TransferService {

    private static final String CB = "accountsService";

    private final AccountsClient accountsClient;

    /**
     * Создает сервис переводов.
     *
     * @param accountsClient клиент accounts-service
     */
    public TransferService(AccountsClient accountsClient) {
        this.accountsClient = accountsClient;
    }

    /**
     * Переводит средства между счетами разных пользователей через accounts-service.
     * Оба события {@code TRANSFER} сохраняются в outbox accounts-service в одной транзакции с изменением балансов.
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
}
