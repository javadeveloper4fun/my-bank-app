package ru.yandex.practicum.cash.service;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import ru.yandex.practicum.cash.client.AccountsClient;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Тест сервиса кассовых операций.
 */
@SpringBootTest(classes = CashServiceTest.TestConfig.class, webEnvironment = SpringBootTest.WebEnvironment.NONE)
class CashServiceTest {

    @Configuration
    @EnableAutoConfiguration
    @Import(CashService.class)
    static class TestConfig {
        @Bean
        MeterRegistry meterRegistry() {
            return new SimpleMeterRegistry();
        }
    }

    @MockitoBean
    private AccountsClient accountsClient;

    @Autowired
    private CashService cashService;

    @Autowired
    private MeterRegistry meterRegistry;

    @BeforeEach
    void setUp() {
        meterRegistry.clear();
    }

    /**
     * Проверяет успешное пополнение через accounts-service.
     */
    @Test
    void depositCallsAccounts() {
        when(accountsClient.deposit("ivan", BigDecimal.valueOf(300)))
                .thenReturn(BigDecimal.valueOf(1300));

        BigDecimal result = cashService.deposit("ivan", BigDecimal.valueOf(300));

        assertEquals(BigDecimal.valueOf(1300), result);
        verify(accountsClient, times(1)).deposit("ivan", BigDecimal.valueOf(300));
    }

    /**
     * Проверяет успешное снятие через accounts-service.
     */
    @Test
    void withdrawCallsAccounts() {
        when(accountsClient.withdraw("ivan", BigDecimal.valueOf(100)))
                .thenReturn(BigDecimal.valueOf(1200));

        BigDecimal result = cashService.withdraw("ivan", BigDecimal.valueOf(100));

        assertEquals(BigDecimal.valueOf(1200), result);
        verify(accountsClient, times(1)).withdraw("ivan", BigDecimal.valueOf(100));
    }

    /**
     * Проверяет, что при отказе accounts-service срабатывает CircuitBreaker fallback и метрика увеличивается один раз.
     */
    @Test
    void withdrawFailureIncrementsFailedMetric() {
        when(accountsClient.withdraw("ivan", BigDecimal.valueOf(500)))
                .thenThrow(new RuntimeException("Connection refused"));

        assertThrows(IllegalStateException.class,
                () -> cashService.withdraw("ivan", BigDecimal.valueOf(500)));

        assertEquals(1.0, meterRegistry.counter("bank.cash.withdraw.failed").count());
    }

    /**
     * Проверяет, что бизнес-отказ 4xx при снятии тоже учитывается в метрике.
     */
    @Test
    void withdrawBusinessRejectionIncrementsFailedMetric() {
        WebClientResponseException badRequest = WebClientResponseException.create(
                400, "Bad Request", HttpHeaders.EMPTY, new byte[0], StandardCharsets.UTF_8);
        when(accountsClient.withdraw("ivan", BigDecimal.valueOf(500))).thenThrow(badRequest);

        assertThrows(WebClientResponseException.class,
                () -> cashService.withdraw("ivan", BigDecimal.valueOf(500)));

        assertEquals(1.0, meterRegistry.counter("bank.cash.withdraw.failed").count());
    }

    /**
     * Проверяет, что успешное пополнение не увеличивает счётчик ошибок снятия.
     */
    @Test
    void depositSuccessDoesNotIncrementWithdrawFailedMetric() {
        when(accountsClient.deposit("ivan", BigDecimal.valueOf(100)))
                .thenReturn(BigDecimal.valueOf(1100));

        BigDecimal result = cashService.deposit("ivan", BigDecimal.valueOf(100));

        assertEquals(BigDecimal.valueOf(1100), result);
        assertEquals(0.0, meterRegistry.counter("bank.cash.withdraw.failed").count());
    }
}
