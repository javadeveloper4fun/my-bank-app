package ru.yandex.practicum.transfer.contract;

import static org.assertj.core.api.Assertions.assertThatCode;

import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.cloud.contract.stubrunner.spring.AutoConfigureStubRunner;
import org.springframework.cloud.contract.stubrunner.spring.StubRunnerProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.reactive.function.client.WebClient;
import ru.yandex.practicum.transfer.client.AccountsClient;
import ru.yandex.practicum.transfer.client.NotificationsClient;

/**
 * Consumer contract-тесты transfer-service против stub'ов accounts/notifications.
 */
@SpringBootTest(
        classes = {AccountsClient.class, NotificationsClient.class, TransferContractConsumerTest.TestConfig.class},
        webEnvironment = SpringBootTest.WebEnvironment.NONE,
        properties = {
                "clients.accounts.url=http://localhost:8085",
                "clients.notifications.url=http://localhost:8086"
        })
@AutoConfigureStubRunner(
        ids = {
            "ru.yandex.practicum:accounts-service:+:stubs:8085",
            "ru.yandex.practicum:notifications-service:+:stubs:8086"
        },
        stubsMode = StubRunnerProperties.StubsMode.LOCAL)
@ActiveProfiles("contract-test")
class TransferContractConsumerTest {

    @Autowired
    private AccountsClient accountsClient;

    @Autowired
    private NotificationsClient notificationsClient;

    /**
     * Проверяет перевод по контракту accounts-service.
     */
    @Test
    void transferUsesAccountsContract() {
        assertThatCode(() -> accountsClient.transfer("ivan", "petr", new BigDecimal("200")))
                .doesNotThrowAnyException();
    }

    /**
     * Проверяет отправку уведомления по контракту notifications-service.
     */
    @Test
    void notifyUsesNotificationsContract() {
        notificationsClient.notify("ivan", "TRANSFER", "Transfer completed");
    }

    /**
     * Тестовая конфигурация WebClient без LoadBalancer.
     */
    @Configuration
    static class TestConfig {

        /**
         * Создает builder WebClient для тестов.
         *
         * @return builder WebClient
         */
        @Bean
        WebClient.Builder webClientBuilder() {
            return WebClient.builder();
        }
    }
}
