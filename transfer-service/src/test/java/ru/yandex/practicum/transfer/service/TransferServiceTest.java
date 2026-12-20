package ru.yandex.practicum.transfer.service;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.yandex.practicum.transfer.client.AccountsClient;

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
}
