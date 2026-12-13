package ru.yandex.practicum.cash.service;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.yandex.practicum.cash.client.AccountsClient;
import ru.yandex.practicum.cash.kafka.NotificationEvent;
import ru.yandex.practicum.cash.kafka.NotificationEventProducer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Юнит-тесты сервиса операций с наличными.
 */
@ExtendWith(MockitoExtension.class)
class CashServiceTest {

    @Mock
    private AccountsClient accountsClient;

    @Mock
    private NotificationEventProducer notificationEventProducer;

    @InjectMocks
    private CashService cashService;

    /**
     * Проверяет успешное пополнение с вызовами клиентов accounts и отправкой события в Kafka.
     */
    @Test
    void depositCallsAccountsAndSendsEvent() {
        when(accountsClient.deposit("ivan", BigDecimal.valueOf(300)))
                .thenReturn(BigDecimal.valueOf(1300));

        BigDecimal result = cashService.deposit("ivan", BigDecimal.valueOf(300));

        assertEquals(BigDecimal.valueOf(1300), result);
        verify(accountsClient, times(1)).deposit("ivan", BigDecimal.valueOf(300));
        verify(notificationEventProducer, times(1))
                .send(ArgumentMatchers.argThat(event ->
                        "DEPOSIT".equals(event.eventType())
                                && "ivan".equals(event.login())
                                && event.source().equals("cash-service")));
    }

    /**
     * Проверяет успешное снятие с вызовами клиентов accounts и отправкой события в Kafka.
     */
    @Test
    void withdrawCallsAccountsAndSendsEvent() {
        when(accountsClient.withdraw("ivan", BigDecimal.valueOf(100)))
                .thenReturn(BigDecimal.valueOf(1200));

        BigDecimal result = cashService.withdraw("ivan", BigDecimal.valueOf(100));

        assertEquals(BigDecimal.valueOf(1200), result);
        verify(accountsClient, times(1)).withdraw("ivan", BigDecimal.valueOf(100));
        verify(notificationEventProducer, times(1))
                .send(ArgumentMatchers.argThat(event ->
                        "WITHDRAW".equals(event.eventType())
                                && "ivan".equals(event.login())
                                && event.source().equals("cash-service")));
    }
}
