package ru.yandex.practicum.transfer.service;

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
import ru.yandex.practicum.transfer.client.AccountsClient;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/**
 * Тест сервиса переводов.
 */
@SpringBootTest(classes = TransferServiceTest.TestConfig.class, webEnvironment = SpringBootTest.WebEnvironment.NONE)
class TransferServiceTest {

    @Configuration
    @EnableAutoConfiguration
    @Import(TransferService.class)
    static class TestConfig {
        @Bean
        MeterRegistry meterRegistry() {
            return new SimpleMeterRegistry();
        }
    }

    @MockitoBean
    private AccountsClient accountsClient;

    @Autowired
    private TransferService transferService;

    @Autowired
    private MeterRegistry meterRegistry;

    @BeforeEach
    void setUp() {
        meterRegistry.clear();
    }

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
     * Проверяет, что при бизнес-отказе 4xx срабатывает fallback и метрика увеличивается один раз.
     */
    @Test
    void transferBusinessRejectionIncrementsMetric() {
        WebClientResponseException badRequest = WebClientResponseException.create(
                400, "Bad Request", HttpHeaders.EMPTY, new byte[0], StandardCharsets.UTF_8);
        doThrow(badRequest).when(accountsClient)
                .transfer("ivan", "petr", BigDecimal.valueOf(500));

        assertThrows(WebClientResponseException.class,
                () -> transferService.transfer("ivan", "petr", BigDecimal.valueOf(500)));

        assertEquals(1.0, meterRegistry.counter("bank.transfer.failed").count());
    }

    /**
     * Проверяет, что при технической ошибке accounts-service срабатывает fallback
     * и метрика увеличивается один раз.
     */
    @Test
    void transferServiceErrorIncrementsMetric() {
        doThrow(new RuntimeException("Timeout")).when(accountsClient)
                .transfer("ivan", "petr", BigDecimal.valueOf(50));

        assertThrows(IllegalStateException.class,
                () -> transferService.transfer("ivan", "petr", BigDecimal.valueOf(50)));

        assertEquals(1.0, meterRegistry.counter("bank.transfer.failed").count());
    }
}
