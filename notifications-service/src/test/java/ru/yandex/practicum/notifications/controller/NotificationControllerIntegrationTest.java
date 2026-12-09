package ru.yandex.practicum.notifications.controller;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import ru.yandex.practicum.notifications.domain.Notification;
import ru.yandex.practicum.notifications.repository.NotificationRepository;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Интеграционные тесты контроллера уведомлений.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class NotificationControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private NotificationRepository notificationRepository;

    /**
     * Очищает таблицу уведомлений перед каждым тестом.
     */
    @BeforeEach
    void setUp() {
        notificationRepository.deleteAll();
    }

    /**
     * Проверяет создание уведомления с ролью USER возвращает 403.
     */
    @Test
    void createNotificationWithUserRoleReturnsForbidden() throws Exception {
        mockMvc.perform(post("/api/notifications")
                        .with(jwt()
                                .authorities(new SimpleGrantedAuthority("ROLE_USER")))
                        .contentType("application/json")
                        .content("{\"login\":\"ivan\",\"eventType\":\"DEPOSIT\",\"message\":\"test\"}"))
                .andExpect(status().isForbidden());
    }

    /**
     * Проверяет создание уведомления с ролями SERVICE и NOTIFICATIONS_WRITE возвращает 200.
     */
    @Test
    void createNotificationWithServiceRolesReturnsOk() throws Exception {
        mockMvc.perform(post("/api/notifications")
                        .with(jwt()
                                .authorities(
                                        new SimpleGrantedAuthority("ROLE_SERVICE"),
                                        new SimpleGrantedAuthority("ROLE_NOTIFICATIONS_WRITE")))
                        .contentType("application/json")
                        .content("{\"login\":\"ivan\",\"eventType\":\"DEPOSIT\",\"message\":\"Пополнение\"}"))
                .andExpect(status().isOk());

        var notifications = notificationRepository.findAll();
        assertNotificationCount(notifications, 1);
        assertEqualsEventType(notifications.get(0), "DEPOSIT");
    }

    private void assertNotificationCount(java.util.List<Notification> notifications, int expected) {
        if (notifications.size() != expected) {
            throw new AssertionError(
                    "Expected %d notifications but was %d".formatted(expected, notifications.size()));
        }
    }

    private void assertEqualsEventType(Notification notification, String expectedType) {
        if (!expectedType.equals(notification.getEventType())) {
            throw new AssertionError(
                    "Expected event type %s but was %s".formatted(expectedType, notification.getEventType()));
        }
    }
}
