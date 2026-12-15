package ru.yandex.practicum.cash.service;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.yandex.practicum.cash.client.AccountsClient;
import ru.yandex.practicum.cash.repository.OutboxRepository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doThrow;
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
    private OutboxRepository outboxRepository;

    @InjectMocks
    private CashService cashService;

    /**
     * Проверяет успешное пополнение с сохранением события в outbox.
     */
    @Test
    void depositCallsAccountsAndSavesOutboxEvent() {
        when(accountsClient.deposit("ivan", BigDecimal.valueOf(300)))
                .thenReturn(BigDecimal.valueOf(1300));

        BigDecimal result = cashService.deposit("ivan", BigDecimal.valueOf(300));

        assertEquals(BigDecimal.valueOf(1300), result);
        verify(accountsClient, times(1)).deposit("ivan", BigDecimal.valueOf(300));
        verify(outboxRepository, times(1)).save(argThat(event ->
                "DEPOSIT".equals(event.getEventType())
                        && "ivan".equals(event.getLogin())
                        && event.getMessage().contains("300")
                        && event.getEventId() != null
                        && !event.isSent()));
    }

    /**
     * Проверяет успешное снятие с сохранением события в outbox.
     */
    @Test
    void withdrawCallsAccountsAndSavesOutboxEvent() {
        when(accountsClient.withdraw("ivan", BigDecimal.valueOf(100)))
                .thenReturn(BigDecimal.valueOf(1200));

        BigDecimal result = cashService.withdraw("ivan", BigDecimal.valueOf(100));

        assertEquals(BigDecimal.valueOf(1200), result);
        verify(accountsClient, times(1)).withdraw("ivan", BigDecimal.valueOf(100));
        verify(outboxRepository, times(1)).save(argThat(event ->
                "WITHDRAW".equals(event.getEventType())
                        && "ivan".equals(event.getLogin())
                        && event.getMessage().contains("100")
                        && event.getEventId() != null
                        && !event.isSent()));
    }

    /**
     * Проверяет, что сбой сохранения outbox не ломает успешный депозит.
     */
    @Test
    void depositSucceedsWhenOutboxSaveFails() {
        when(accountsClient.deposit("ivan", BigDecimal.valueOf(300)))
                .thenReturn(BigDecimal.valueOf(1300));
        doThrow(new RuntimeException("DB down")).when(outboxRepository).save(any());

        BigDecimal result = cashService.deposit("ivan", BigDecimal.valueOf(300));

        assertEquals(BigDecimal.valueOf(1300), result);
        verify(accountsClient, times(1)).deposit("ivan", BigDecimal.valueOf(300));
    }
}
