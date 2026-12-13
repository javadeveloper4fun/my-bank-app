package ru.yandex.practicum.notifications.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.test.annotation.DirtiesContext;
import ru.yandex.practicum.notifications.domain.Notification;
import ru.yandex.practicum.notifications.repository.NotificationRepository;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Интеграционный тест консьюмера событий уведомлений notifications-service через встроенный Kafka.
 */
@SpringBootTest
@EmbeddedKafka(topics = "bank.notifications", partitions = 3)
@DirtiesContext
class NotificationEventListenerTest {

    @Autowired
    private KafkaTemplate<String, Object> kafkaTemplate;

    @Autowired
    private EmbeddedKafkaBroker embeddedKafka;

    @Autowired
    private NotificationRepository notificationRepository;

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    /**
     * Проверяет чтение события из Kafka и сохранение в БД (at-least-once).
     */
    @Test
    void consumeEventAndSaveToDb() throws Exception {
        notificationRepository.deleteAll();

        NotificationEvent event = new NotificationEvent(
                null, "DEPOSIT", "ivan",
                "Пополнение на сумму 300",
                "cash-service", null
        );

        kafkaTemplate.send("bank.notifications", "ivan", objectMapper.writeValueAsString(event)).get();

        // Ждём обработки события консьюмером (at-least-once — возможны дубли)
        int attempts = 0;
        while (notificationRepository.count() == 0 && attempts++ < 100) {
            Thread.sleep(100);
        }

        long count = notificationRepository.count();
        assertThat(count).isGreaterThanOrEqualTo(1);
        java.util.List<Notification> saved = notificationRepository.findAll();
        Notification ivanNotification = saved.stream()
                .filter(n -> "ivan".equals(n.getLogin()) && "DEPOSIT".equals(n.getEventType()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Уведомление DEPOSIT для логина ivan не найдено"));
        assertThat(ivanNotification.getMessage()).isEqualTo("Пополнение на сумму 300");
    }
}
