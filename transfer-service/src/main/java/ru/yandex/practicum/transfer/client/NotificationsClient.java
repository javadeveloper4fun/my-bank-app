package ru.yandex.practicum.transfer.client;

import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

/**
 * Клиент notifications-service.
 */
@Component
public class NotificationsClient {

    private static final Logger LOG = LoggerFactory.getLogger(NotificationsClient.class);

    private final WebClient webClient;
    private final String baseUrl;

    /**
     * Создает клиента уведомлений.
     *
     * @param builder builder WebClient
     * @param baseUrl базовый URL notifications-service
     */
    public NotificationsClient(WebClient.Builder builder,
                               @Value("${clients.notifications.url:http://notifications-service}") String baseUrl) {
        this.webClient = builder.build();
        this.baseUrl = baseUrl;
    }

    /**
     * Отправляет уведомление.
     *
     * @param login     логин пользователя
     * @param eventType тип события
     * @param message   сообщение
     */
    public void notify(String login, String eventType, String message) {
        try {
            webClient.post()
                    .uri(baseUrl + "/api/notifications")
                    .bodyValue(Map.of("login", login, "eventType", eventType, "message", message))
                    .retrieve()
                    .toBodilessEntity()
                    .block();
        } catch (Exception ex) {
            LOG.warn("Не удалось отправить уведомление {} для {}: {}", eventType, login, ex.getMessage());
        }
    }
}
