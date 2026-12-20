package ru.yandex.practicum.transfer.service;

import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.micrometer.core.instrument.MeterRegistry;
import java.math.BigDecimal;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import ru.yandex.practicum.transfer.client.AccountsClient;

/**
 * Сервис переводов между счетами.
 */
@Service
public class TransferService {

    private static final String CB = "accountsService";
    private static final String METRIC_TRANSFER_FAILED = "bank.transfer.failed";
    private static final Logger LOG = LoggerFactory.getLogger(TransferService.class);

    private final AccountsClient accountsClient;
    private final MeterRegistry meterRegistry;

    /**
     * Создаёт сервис переводов.
     *
     * @param accountsClient клиент accounts-service
     * @param meterRegistry  реестр метрик Micrometer
     */
    public TransferService(AccountsClient accountsClient, MeterRegistry meterRegistry) {
        this.accountsClient = accountsClient;
        this.meterRegistry = meterRegistry;
    }

    /**
     * Переводит средства между счетами разных пользователей через accounts-service.
     * Оба события {@code TRANSFER} сохраняются в outbox accounts-service в одной транзакции и отправляются в Kafka.
     *
     * @param fromLogin логин отправителя
     * @param toLogin   логин получателя
     * @param amount    сумма перевода
     */
    @CircuitBreaker(name = CB, fallbackMethod = "fallback")
    public void transfer(String fromLogin, String toLogin, BigDecimal amount) {
        LOG.debug("Запрос перевода: fromLogin={}, toLogin={}, amount={}", fromLogin, toLogin, amount);
        if (fromLogin != null && fromLogin.equals(toLogin)) {
            LOG.warn("Отклонён перевод самому себе: fromLogin={}, toLogin={}, amount={}",
                    fromLogin, toLogin, amount);
            throw new IllegalArgumentException("Нельзя переводить средства самому себе");
        }
        accountsClient.transfer(fromLogin, toLogin, amount);
        LOG.info("Перевод выполнен: fromLogin={}, toLogin={}, amount={}", fromLogin, toLogin, amount);
    }

    /**
     * Fallback при ошибке перевода через accounts-service.
     *
     * @param fromLogin логин отправителя
     * @param toLogin   логин получателя
     * @param amount    сумма перевода
     * @param ex        исключение
     */
    public void fallback(String fromLogin, String toLogin, BigDecimal amount, Throwable ex) {
        meterRegistry.counter(METRIC_TRANSFER_FAILED,
                "from_login", safeLogin(fromLogin),
                "to_login", safeLogin(toLogin)).increment();
        if (ex instanceof WebClientResponseException response && response.getStatusCode().is4xxClientError()) {
            LOG.warn("Отказ при переводе: fromLogin={}, toLogin={}, amount={}, status={}",
                    fromLogin, toLogin, amount, response.getStatusCode());
            throw response;
        }
        if (ex instanceof IllegalArgumentException illegalArgumentException) {
            throw illegalArgumentException;
        }
        LOG.error("Ошибка сервиса счетов при переводе: fromLogin={}, toLogin={}, amount={}",
                fromLogin, toLogin, amount, ex);
        throw new IllegalStateException("Сервис временно недоступен", ex);
    }

    private String safeLogin(String login) {
        return login != null ? login : "unknown";
    }
}
