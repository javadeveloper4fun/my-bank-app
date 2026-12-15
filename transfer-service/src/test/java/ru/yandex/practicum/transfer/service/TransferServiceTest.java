package ru.yandex.practicum.transfer.service;

import java.math.BigDecimal;
import java.util.List;
import java.util.stream.StreamSupport;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.yandex.practicum.transfer.client.AccountsClient;
import ru.yandex.practicum.transfer.domain.OutboxEvent;
import ru.yandex.practicum.transfer.repository.OutboxRepository;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/**
 * Юнит-тесты сервиса переводов.
 */
@ExtendWith(MockitoExtension.class)
class TransferServiceTest {

    @Mock
    private AccountsClient accountsClient;

    @Mock
    private OutboxRepository outboxRepository;

    @InjectMocks
    private TransferService transferService;

    /**
     * Проверяет успешный перевод с сохранением двух событий в outbox.
     */
    @Test
    void transferCallsAccountsAndSavesTwoEvents() {
        doNothing().when(accountsClient)
                .transfer("ivan", "petr", BigDecimal.valueOf(300));

        transferService.transfer("ivan", "petr", BigDecimal.valueOf(300));

        verify(accountsClient, times(1)).transfer("ivan", "petr", BigDecimal.valueOf(300));
        verify(outboxRepository, times(1)).saveAll(argThat(iterable -> {
            List<OutboxEvent> events = StreamSupport.stream(iterable.spliterator(), false).toList();
            return events.size() == 2
                    && events.stream().allMatch(e -> "TRANSFER".equals(e.getEventType()) && !e.isSent())
                    && events.stream().allMatch(e -> e.getEventId() != null)
                    && events.stream().anyMatch(e -> "ivan".equals(e.getLogin()) && e.getMessage().contains("petr"))
                    && events.stream().anyMatch(e -> "petr".equals(e.getLogin()) && e.getMessage().contains("ivan"));
        }));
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
     * Проверяет, что сбой сохранения outbox не ломает успешный перевод.
     */
    @Test
    void transferSucceedsWhenOutboxSaveFails() {
        doNothing().when(accountsClient)
                .transfer("ivan", "petr", BigDecimal.valueOf(300));
        doThrow(new RuntimeException("DB down")).when(outboxRepository).saveAll(any());

        assertDoesNotThrow(() -> transferService.transfer("ivan", "petr", BigDecimal.valueOf(300)));
        verify(accountsClient, times(1)).transfer("ivan", "petr", BigDecimal.valueOf(300));
    }
}
