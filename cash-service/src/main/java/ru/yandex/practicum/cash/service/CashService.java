package ru.yandex.practicum.cash.service;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import java.math.BigDecimal;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import ru.yandex.practicum.cash.client.AccountsClient;

/**
 * Сервис операций с наличными.
 */
@Service
public class CashService {

    private static final String CB = "accountsService";

    private final AccountsClient accountsClient;

    /**
     * Создает сервис наличных операций.
     *
     * @param accountsClient клиент accounts-service
     */
    public CashService(AccountsClient accountsClient) {
        this.accountsClient = accountsClient;
    }

    /**
     * Пополняет счёт пользователя через accounts-service.
     * Событие {@code DEPOSIT} сохраняется в outbox accounts-service в одной транзакции с изменением баланса.
     *
     * @param login  логин пользователя
     * @param amount сумма
     * @return новый баланс
     */
    @CircuitBreaker(name = CB, fallbackMethod = "fallbackBalance")
    public BigDecimal deposit(String login, BigDecimal amount) {
        return accountsClient.deposit(login, amount);
    }

    /**
     * Снимает средства со счёта через accounts-service.
     * Событие {@code WITHDRAW} сохраняется в outbox accounts-service в одной транзакции с изменением баланса.
     *
     * @param login  логин пользователя
     * @param amount сумма
     * @return новый баланс
     */
    @CircuitBreaker(name = CB, fallbackMethod = "fallbackBalance")
    public BigDecimal withdraw(String login, BigDecimal amount) {
        return accountsClient.withdraw(login, amount);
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
}
