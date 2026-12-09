package ru.yandex.practicum.cash.service;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import java.math.BigDecimal;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import ru.yandex.practicum.cash.client.AccountsClient;
import ru.yandex.practicum.cash.client.NotificationsClient;

/**
 * Сервис операций с наличными.
 */
@Service
public class CashService {

    private static final String CB = "accountsService";

    private final AccountsClient accountsClient;
    private final NotificationsClient notificationsClient;

    /**
     * Создает сервис наличных операций.
     *
     * @param accountsClient      клиент accounts-service
     * @param notificationsClient клиент notifications-service
     */
    public CashService(AccountsClient accountsClient, NotificationsClient notificationsClient) {
        this.accountsClient = accountsClient;
        this.notificationsClient = notificationsClient;
    }

    /**
     * Пополняет счет пользователя.
     *
     * @param login  логин пользователя
     * @param amount сумма
     * @return новый баланс
     */
    @CircuitBreaker(name = CB, fallbackMethod = "fallbackBalance")
    public BigDecimal deposit(String login, BigDecimal amount) {
        BigDecimal balance = accountsClient.deposit(login, amount);
        notificationsClient.notify(login, "DEPOSIT", "Пополнение на сумму " + amount);
        return balance;
    }

    /**
     * Снимает средства со счета пользователя.
     *
     * @param login  логин пользователя
     * @param amount сумма
     * @return новый баланс
     */
    @CircuitBreaker(name = CB, fallbackMethod = "fallbackBalance")
    public BigDecimal withdraw(String login, BigDecimal amount) {
        BigDecimal balance = accountsClient.withdraw(login, amount);
        notificationsClient.notify(login, "WITHDRAW", "Снятие на сумму " + amount);
        return balance;
    }

    /**
     * Fallback для недоступного accounts-service.
     *
     * @param login  логин
     * @param amount сумма
     * @param ex     ошибка
     * @return никогда не возвращает значение
     */
    public BigDecimal fallbackBalance(String login, BigDecimal amount, Throwable ex) {
        if (ex instanceof WebClientResponseException response && response.getStatusCode().is4xxClientError()) {
            throw response;
        }
        throw new IllegalStateException("Сервис счетов временно недоступен", ex);
    }
}
