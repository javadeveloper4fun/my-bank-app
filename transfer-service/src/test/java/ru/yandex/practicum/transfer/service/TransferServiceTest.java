package ru.yandex.practicum.transfer.service;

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
import ru.yandex.practicum.transfer.client.AccountsClient;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/**
 * Юнит-тесты сервиса переводов.
 */
@ExtendWith(MockitoExtension.class)
class TransferServiceTest {

    @Mock
    private AccountsClient accountsClient;

    @Spy
    private MeterRegistry meterRegistry = new SimpleMeterRegistry();

    @InjectMocks
    private TransferService transferService;

    /**
     * Проверяет успешный перевод через accounts-service.
     */
    @Test
    void transferCallsAccounts() {
        doNothing().when(accountsClient)
                .transfer("ivan", "petr", BigDecimal.valueOf(300));

        transferService.transfer("ivan", "petr", BigDecimal.valueOf(300));

        verify(accountsClient, times(1)).transfer("ivan", "petr", BigDecimal.valueOf(300));
    }

    /**
     * Проверяет запрет перевода самому себе.
     */
    @Test
    void transferToSelfThrowsException() {
        assertThrows(IllegalArgumentException.class,
                () -> transferService.transfer("ivan", "ivan", BigDecimal.valueOf(100)));
    }

    /**
     * Проверяет инкремент метрики и проброс 4xx при отказе перевода.
     */
    @Test
    void fallbackIncrementsMetricOnBusinessRejection() {
        WebClientResponseException badRequest = WebClientResponseException.create(
                400, "Bad Request", HttpHeaders.EMPTY, new byte[0], StandardCharsets.UTF_8);

        assertThrows(WebClientResponseException.class,
                () -> transferService.fallback("ivan", "petr", BigDecimal.valueOf(500), badRequest));

        assertEquals(1.0,
                meterRegistry.counter("bank.transfer.failed", "from_login", "ivan", "to_login", "petr").count());
    }

    /**
     * Проверяет инкремент метрики для self-transfer и технической ошибки.
     */
    @Test
    void fallbackIncrementsMetricOnSelfTransferAndServiceError() {
        assertThrows(IllegalArgumentException.class,
                () -> transferService.fallback("ivan", "ivan", BigDecimal.valueOf(100),
                        new IllegalArgumentException("Нельзя переводить средства самому себе")));
        assertEquals(1.0,
                meterRegistry.counter("bank.transfer.failed", "from_login", "ivan", "to_login", "ivan").count());

        assertThrows(IllegalStateException.class,
                () -> transferService.fallback(null, null, BigDecimal.valueOf(50),
                        new RuntimeException("Timeout")));
        assertEquals(1.0,
                meterRegistry.counter("bank.transfer.failed", "from_login", "unknown", "to_login", "unknown")
                        .count());
    }
}
