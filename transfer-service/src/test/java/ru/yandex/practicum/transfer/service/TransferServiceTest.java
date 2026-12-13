package ru.yandex.practicum.transfer.service;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.yandex.practicum.transfer.client.AccountsClient;
import ru.yandex.practicum.transfer.kafka.NotificationEvent;
import ru.yandex.practicum.transfer.kafka.NotificationEventProducer;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Юнит-тесты сервиса переводов.
 */
@ExtendWith(MockitoExtension.class)
class TransferServiceTest {

    @Mock
    private AccountsClient accountsClient;

    @Mock
    private NotificationEventProducer notificationEventProducer;

    @InjectMocks
    private TransferService transferService;

    /**
     * Проверяет успешный перевод с вызовами клиентов accounts и отправкой двух событий в Kafka.
     */
    @Test
    void transferCallsAccountsAndSendsTwoEvents() {
        doNothing().when(accountsClient)
                .transfer("ivan", "petr", BigDecimal.valueOf(300));

        transferService.transfer("ivan", "petr", BigDecimal.valueOf(300));

        verify(accountsClient, times(1)).transfer("ivan", "petr", BigDecimal.valueOf(300));
        verify(notificationEventProducer, times(1))
                .send(ArgumentMatchers.argThat(event ->
                        "TRANSFER".equals(event.eventType())
                                && "ivan".equals(event.login())
                                && event.message().contains("Перевод 300 пользователю petr")
                                && event.source().equals("transfer-service")));
        verify(notificationEventProducer, times(1))
                .send(ArgumentMatchers.argThat(event ->
                        "TRANSFER".equals(event.eventType())
                                && "petr".equals(event.login())
                                && event.message().contains("Получен перевод 300 от ivan")
                                && event.source().equals("transfer-service")));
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
