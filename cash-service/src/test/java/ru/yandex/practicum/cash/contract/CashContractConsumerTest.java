package ru.yandex.practicum.cash.contract;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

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
import org.springframework.web.reactive.function.client.WebClientResponseException;
import ru.yandex.practicum.cash.client.AccountsClient;
import ru.yandex.practicum.cash.client.NotificationsClient;

/**
 * Consumer contract-тесты cash-service против stub'ов accounts/notifications.
 */
@SpringBootTest(
        classes = {AccountsClient.class, NotificationsClient.class, CashContractConsumerTest.TestConfig.class},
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
class CashContractConsumerTest {

    @Autowired
    private AccountsClient accountsClient;

    @Autowired
    private NotificationsClient notificationsClient;

    /**
     * Проверяет депозит по контракту accounts-service.
     */
    @Test
    void depositUsesAccountsContract() {
        BigDecimal balance = accountsClient.deposit("ivan", new BigDecimal("100"));
        assertThat(balance).isEqualByComparingTo("1100.00");
    }

    /**
     * Проверяет снятие по контракту accounts-service.
     */
    @Test
    void withdrawUsesAccountsContract() {
        BigDecimal balance = accountsClient.withdraw("ivan", new BigDecimal("100"));
        assertThat(balance).isEqualByComparingTo("900.00");
    }

    /**
     * Проверяет маппинг 400 при недостатке средств по контракту.
     */
    @Test
    void withdrawInsufficientFundsUsesAccountsContract() {
        assertThatThrownBy(() -> accountsClient.withdraw("ivan", new BigDecimal("999999")))
                .isInstanceOf(WebClientResponseException.BadRequest.class);
    }

    /**
     * Проверяет отправку уведомления по контракту notifications-service.
     */
    @Test
    void notifyUsesNotificationsContract() {
        notificationsClient.notify("ivan", "DEPOSIT", "Deposit completed");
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
