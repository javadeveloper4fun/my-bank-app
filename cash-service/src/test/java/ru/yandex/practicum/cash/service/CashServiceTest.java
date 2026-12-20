package ru.yandex.practicum.cash.service;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import ru.yandex.practicum.cash.client.AccountsClient;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Юнит-тесты сервиса кассовых операций.
 */
@ExtendWith(MockitoExtension.class)
class CashServiceTest {

    @Mock
    private AccountsClient accountsClient;

    @Spy
    private MeterRegistry meterRegistry = new SimpleMeterRegistry();

    @InjectMocks
    private CashService cashService;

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
     * Проверяет инкремент метрики и проброс 4xx при отказе снятия.
     */
    @Test
    void withdrawFailureIncrementsFailedMetric() {
        WebClientResponseException badRequest = WebClientResponseException.create(
                400, "Bad Request", HttpHeaders.EMPTY, new byte[0], StandardCharsets.UTF_8);

        assertThrows(WebClientResponseException.class,
                () -> cashService.fallbackWithdraw("ivan", BigDecimal.valueOf(500), badRequest));

        assertEquals(1.0, meterRegistry.counter("bank.cash.withdraw.failed", "login", "ivan").count());
    }

    /**
     * Проверяет инкремент метрики при технической ошибке снятия и fallback unknown.
     */
    @Test
    void fallbackWithdrawRecordsMetricOnServiceError() {
        assertThrows(IllegalStateException.class,
                () -> cashService.fallbackWithdraw("ivan", BigDecimal.valueOf(200),
                        new RuntimeException("Connection refused")));
        assertEquals(1.0, meterRegistry.counter("bank.cash.withdraw.failed", "login", "ivan").count());

        assertThrows(IllegalStateException.class,
                () -> cashService.fallbackWithdraw(null, BigDecimal.valueOf(50),
                        new RuntimeException("Timeout")));
        assertEquals(1.0, meterRegistry.counter("bank.cash.withdraw.failed", "login", "unknown").count());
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
        assertEquals(0.0, meterRegistry.counter("bank.cash.withdraw.failed", "login", "ivan").count());
    }
}
