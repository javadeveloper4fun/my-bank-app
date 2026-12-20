package ru.yandex.practicum.cash.service;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.micrometer.core.instrument.MeterRegistry;
import java.math.BigDecimal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import ru.yandex.practicum.cash.client.AccountsClient;

/**
 * Сервис операций с наличными.
 */
@Service
public class CashService {

    private static final String CB = "accountsService";
    private static final String METRIC_WITHDRAW_FAILED = "bank.cash.withdraw.failed";
    private static final Logger LOG = LoggerFactory.getLogger(CashService.class);

    private final AccountsClient accountsClient;
    private final MeterRegistry meterRegistry;

    /**
     * Создаёт сервис кассовых операций.
     *
     * @param accountsClient клиент accounts-service
     * @param meterRegistry  реестр метрик Micrometer
     */
    public CashService(AccountsClient accountsClient, MeterRegistry meterRegistry) {
        this.accountsClient = accountsClient;
        this.meterRegistry = meterRegistry;
    }

    /**
     * Пополняет счёт пользователя через accounts-service.
     * Событие {@code DEPOSIT} сохраняется в outbox accounts-service и после транзакции отправляется в Kafka.
     *
     * @param login  логин пользователя
     * @param amount сумма
     * @return новый баланс
     */
    @CircuitBreaker(name = CB, fallbackMethod = "fallbackDeposit")
    public BigDecimal deposit(String login, BigDecimal amount) {
        LOG.debug("Запрос пополнения: login={}, amount={}", login, amount);
        BigDecimal balance = accountsClient.deposit(login, amount);
        LOG.info("Пополнение выполнено: login={}, amount={}, newBalance={}", login, amount, balance);
        return balance;
    }

    /**
     * Снимает средства со счёта через accounts-service.
     * Событие {@code WITHDRAW} сохраняется в outbox accounts-service и после транзакции отправляется в Kafka.
     *
     * @param login  логин пользователя
     * @param amount сумма
     * @return новый баланс
     */
    @CircuitBreaker(name = CB, fallbackMethod = "fallbackWithdraw")
    public BigDecimal withdraw(String login, BigDecimal amount) {
        LOG.debug("Запрос снятия: login={}, amount={}", login, amount);
        BigDecimal balance = accountsClient.withdraw(login, amount);
        LOG.info("Снятие выполнено: login={}, amount={}, newBalance={}", login, amount, balance);
        return balance;
    }

    /**
     * Fallback при ошибке пополнения через accounts-service.
     *
     * @param login  логин пользователя
     * @param amount сумма
     * @param ex     ошибка
     * @return не возвращается, всегда выбрасывает исключение
     */
    public BigDecimal fallbackDeposit(String login, BigDecimal amount, Throwable ex) {
        if (ex instanceof WebClientResponseException response && response.getStatusCode().is4xxClientError()) {
            LOG.warn("Отказ при пополнении: login={}, amount={}, status={}",
                    login, amount, response.getStatusCode());
            throw response;
        }
        LOG.error("Ошибка сервиса счетов при пополнении: login={}, amount={}", login, amount, ex);
        throw new IllegalStateException("Сервис временно недоступен", ex);
    }

    /**
     * Fallback при ошибке снятия средств через accounts-service.
     *
     * @param login  логин пользователя
     * @param amount сумма
     * @param ex     ошибка
     * @return не возвращается, всегда выбрасывает исключение
     */
    public BigDecimal fallbackWithdraw(String login, BigDecimal amount, Throwable ex) {
        meterRegistry.counter(METRIC_WITHDRAW_FAILED, "login", login != null ? login : "unknown").increment();
        if (ex instanceof WebClientResponseException response && response.getStatusCode().is4xxClientError()) {
            LOG.warn("Отказ при снятии средств: login={}, amount={}, status={}",
                    login, amount, response.getStatusCode());
            throw response;
        }
        LOG.error("Ошибка сервиса счетов при снятии: login={}, amount={}", login, amount, ex);
        throw new IllegalStateException("Сервис временно недоступен", ex);
    }
}
