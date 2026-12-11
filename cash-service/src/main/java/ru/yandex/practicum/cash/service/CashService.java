package ru.yandex.practicum.cash.service;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import java.math.BigDecimal;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import ru.yandex.practicum.cash.client.AccountsClient;
import ru.yandex.practicum.cash.kafka.NotificationEvent;
import ru.yandex.practicum.cash.kafka.NotificationEventProducer;

/**
 * Сервис операций с наличными.
 */
@Service
public class CashService {

    private static final String CB = "accountsService";

    private final AccountsClient accountsClient;
    private final NotificationEventProducer notificationEventProducer;

    /**
     * Создает сервис наличных операций.
     *
     * @param accountsClient        клиент accounts-service
     * @param notificationEventProducer продюсер событий уведомлений в Kafka
     */
    public CashService(AccountsClient accountsClient,
                       NotificationEventProducer notificationEventProducer) {
        this.accountsClient = accountsClient;
        this.notificationEventProducer = notificationEventProducer;
    }

    /**
     * Пополняет счет пользователя. После успешного пополнения публикует событие DEPOSIT в Kafka.
     *
     * @param login  логин пользователя
     * @param amount сумма
     * @return новый баланс
     */
    @CircuitBreaker(name = CB, fallbackMethod = "fallbackBalance")
    public BigDecimal deposit(String login, BigDecimal amount) {
        BigDecimal balance = accountsClient.deposit(login, amount);
        notificationEventProducer.send(new NotificationEvent(
                null,
                "DEPOSIT",
                login,
                "Пополнение на сумму " + amount,
                "cash-service",
                null
        ));
        return balance;
    }

    /**
     * Снимает средства со счета пользователя. После успешного снятия публикует событие WITHDRAW в Kafka.
     *
     * @param login  логин пользователя
     * @param amount сумма
     * @return новый баланс
     */
    @CircuitBreaker(name = CB, fallbackMethod = "fallbackBalance")
    public BigDecimal withdraw(String login, BigDecimal amount) {
        BigDecimal balance = accountsClient.withdraw(login, amount);
        notificationEventProducer.send(new NotificationEvent(
                null,
                "WITHDRAW",
                login,
                "Снятие на сумму " + amount,
                "cash-service",
                null
        ));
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
