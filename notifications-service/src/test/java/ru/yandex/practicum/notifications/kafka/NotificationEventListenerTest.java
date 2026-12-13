package ru.yandex.practicum.notifications.kafka;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import ru.yandex.practicum.notifications.domain.Notification;
import ru.yandex.practicum.notifications.repository.NotificationRepository;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Интеграционный тест консьюмера событий уведомлений notifications-service через встроенный Kafka.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.NONE)
@ActiveProfiles("test")
@EmbeddedKafka(topics = "bank.notifications", partitions = 3)
@TestPropertySource(properties = {
        "spring.kafka.bootstrap-servers=${spring.embedded.kafka.brokers}",
        "spring.kafka.producer.key-serializer=org.apache.kafka.common.serialization.StringSerializer",
        "spring.kafka.producer.value-serializer=org.springframework.kafka.support.serializer.JsonSerializer",
        "spring.kafka.producer.properties.spring.json.add.type.headers=false"
})
@DirtiesContext
class NotificationEventListenerTest {

    @Autowired
    private KafkaTemplate<String, Object> kafkaTemplate;

    @Autowired
    private NotificationRepository notificationRepository;

    /**
     * Проверяет чтение события из Kafka и сохранение в БД (at-least-once).
     *
     * @throws Exception при ошибке отправки в тестовый брокер
     */
    @Test
    void consumeEventAndSaveToDb() throws Exception {
        notificationRepository.deleteAll();

        NotificationEvent event = new NotificationEvent(
                null, "DEPOSIT", "ivan",
                "Пополнение на сумму 300",
                "cash-service", null
        );

        kafkaTemplate.send("bank.notifications", "ivan", event).get();

        int attempts = 0;
        while (notificationRepository.count() == 0 && attempts++ < 100) {
            Thread.sleep(100);
        }

        long count = notificationRepository.count();
        assertThat(count).isGreaterThanOrEqualTo(1);
        List<Notification> saved = notificationRepository.findAll();
        Notification ivanNotification = saved.stream()
                .filter(n -> "ivan".equals(n.getLogin()) && "DEPOSIT".equals(n.getEventType()))
                .findFirst()
                .orElseThrow(() -> new AssertionError("Уведомление DEPOSIT для логина ivan не найдено"));
        assertThat(ivanNotification.getMessage()).isEqualTo("Пополнение на сумму 300");
    }
}
