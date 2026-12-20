package ru.yandex.practicum.accounts.controller;

import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.actuate.observability.AutoConfigureObservability;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import ru.yandex.practicum.accounts.domain.Account;
import ru.yandex.practicum.accounts.domain.OutboxEvent;
import ru.yandex.practicum.accounts.repository.AccountRepository;
import ru.yandex.practicum.accounts.repository.OutboxRepository;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Интеграционные тесты контроллера аккаунтов.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
@AutoConfigureObservability
@ActiveProfiles("test")
class AccountControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private OutboxRepository outboxRepository;

    /**
     * Очищает тестовые данные перед каждым тестом.
     */
    @BeforeEach
    void setUp() {
        accountRepository.deleteAll();
        outboxRepository.deleteAll();
        Account account = new Account();
        account.setLogin("ivan");
        account.setName("Иван Иванов");
        account.setBirthDate(LocalDate.of(2000, 1, 1));
        account.setBalance(BigDecimal.valueOf(1000));
        accountRepository.save(account);
    }

    /**
     * Проверяет доступ к профилю без токена: возвращает 401.
     */
    @Test
    void getProfileWithoutTokenReturnsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/accounts/me"))
                .andExpect(status().isUnauthorized());
    }

    /**
     * Проверяет доступ к профилю с ролью USER: возвращает 200 и данные профиля.
     */
    @Test
    void getProfileWithUserRoleReturnsOk() throws Exception {
        mockMvc.perform(get("/api/accounts/me")
                        .with(jwt()
                                .authorities(new SimpleGrantedAuthority("ROLE_USER"))
                                .jwt(j -> j.claim("preferred_username", "ivan"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.login").value("ivan"))
                .andExpect(jsonPath("$.name").value("Иван Иванов"))
                .andExpect(jsonPath("$.balance").value(1000.00));
    }

    /**
     * Проверяет обновление профиля с возрастом менее 18 лет: возвращает 400.
     */
    @Test
    void updateProfileUnderAgeReturnsBadRequest() throws Exception {
        mockMvc.perform(put("/api/accounts/me")
                        .with(jwt()
                                .authorities(new SimpleGrantedAuthority("ROLE_USER"))
                                .jwt(j -> j.claim("preferred_username", "ivan")))
                        .contentType("application/json")
                        .content("{\"name\":\"Юзер\",\"birthDate\":\"2010-01-01\"}"))
                .andExpect(status().isBadRequest());
    }

    /**
     * Проверяет успешное обновление профиля с валидным возрастом и создание outbox-события.
     */
    @Test
    void updateProfileValidAgeSavesProfileAndOutboxEvent() throws Exception {
        mockMvc.perform(put("/api/accounts/me")
                        .with(jwt()
                                .authorities(new SimpleGrantedAuthority("ROLE_USER"))
                                .jwt(j -> j.claim("preferred_username", "ivan")))
                        .contentType("application/json")
                        .content("{\"name\":\"Иван Новый\",\"birthDate\":\"2001-01-01\"}"))
                .andExpect(status().isOk());

        var events = outboxRepository.findBySentFalseOrderByIdAsc();
        assertOutboxEventCount(events, 1);
        assertEqualsEventType(events.get(0), "PROFILE_UPDATE");
    }

    /**
     * Проверяет внутреннее пополнение с ролью USER: возвращает 403.
     */
    @Test
    void internalDepositWithUserRoleReturnsForbidden() throws Exception {
        mockMvc.perform(post("/api/accounts/internal/deposit")
                        .with(jwt()
                                .authorities(new SimpleGrantedAuthority("ROLE_USER")))
                        .contentType("application/json")
                        .content("{\"login\":\"ivan\",\"amount\":100}"))
                .andExpect(status().isForbidden());
    }

    /**
     * Проверяет внутреннее пополнение с ролями SERVICE и ACCOUNTS_WRITE: возвращает 200.
     */
    @Test
    void internalDepositWithServiceRolesReturnsOk() throws Exception {
        mockMvc.perform(post("/api/accounts/internal/deposit")
                        .with(jwt()
                                .authorities(
                                        new SimpleGrantedAuthority("ROLE_SERVICE"),
                                        new SimpleGrantedAuthority("ROLE_ACCOUNTS_WRITE"))
                                .jwt(j -> j.claim("preferred_username", "service")))
                        .contentType("application/json")
                        .content("{\"login\":\"ivan\",\"amount\":100}"))
                .andExpect(status().isOk())
                .andExpect(content().string("1100.00"));
    }

    /**
     * Проверяет доступность эндпоинта /actuator/prometheus и наличие базовых метрик.
     */
    @Test
    void prometheusEndpointExposesMetricsWithoutAuthentication() throws Exception {
        mockMvc.perform(get("/api/accounts/me"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/actuator/prometheus"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("http_server_requests_seconds")))
                .andExpect(content().string(containsString("application=\"accounts-service\"")));
    }

    private void assertOutboxEventCount(java.util.List<OutboxEvent> events, int expected) {
        if (events.size() != expected) {
            throw new AssertionError(
                    "Expected %d outbox events but was %d".formatted(expected, events.size()));
        }
    }

    private void assertEqualsEventType(OutboxEvent event, String expectedType) {
        if (!expectedType.equals(event.getEventType())) {
            throw new AssertionError(
                    "Expected event type %s but was %s".formatted(expectedType, event.getEventType()));
        }
    }
}
