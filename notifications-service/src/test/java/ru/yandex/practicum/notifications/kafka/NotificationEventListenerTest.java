package ru.yandex.practicum.notifications.kafka;

import io.micrometer.core.instrument.MeterRegistry;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.TestPropertySource;
import ru.yandex.practicum.notifications.domain.Notification;
import ru.yandex.practicum.notifications.repository.NotificationRepository;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Интеграционный тест потребителя notifications-service:
 * сохранение, идемпотентность по eventId и отправка сбойных сообщений в DLT.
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

    @Autowired
    private EmbeddedKafkaBroker embeddedKafka;

    @Autowired
    private MeterRegistry meterRegistry;

    /**
     * Очищает сохранённые уведомления перед каждым тестом.
     */
    @BeforeEach
    void setUp() {
        notificationRepository.deleteAll();
    }

    /**
     * Проверяет чтение события из Kafka и сохранение в БД (at-least-once).
     *
     * @throws Exception при ошибке отправки в тестовый брокер
     */
    @Test
    void consumeEventAndSaveToDb() throws Exception {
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
        assertThat(ivanNotification.getEventId()).isNotNull();
    }

    /**
     * Проверяет идемпотентность: повторное событие с тем же eventId не создаёт дубликата.
     *
     * @throws Exception при ошибке отправки в тестовый брокер
     */
    @Test
    void duplicateEventIdIsIgnored() throws Exception {
        String eventId = UUID.randomUUID().toString();
        NotificationEvent event = new NotificationEvent(
                eventId, "DEPOSIT", "ivan",
                "Пополнение на сумму 300",
                "accounts-service", null
        );

        kafkaTemplate.send("bank.notifications", "ivan", event).get();
        kafkaTemplate.send("bank.notifications", "ivan", event).get();

        int attempts = 0;
        while (notificationRepository.count() == 0 && attempts++ < 100) {
            Thread.sleep(100);
        }
        Thread.sleep(2000);

        List<Notification> saved = notificationRepository.findAll();
        assertThat(saved).hasSize(1);
        assertThat(saved.get(0).getEventId()).isEqualTo(eventId);
        assertThat(saved.get(0).getLogin()).isEqualTo("ivan");
    }

    /**
     * Проверяет, что сбойное сообщение по логике 2 основных попыток попадает в bank.notifications.DLT.
     *
     * @throws Exception при ошибке отправки в тестовый брокер
     */
    @Test
    void failedRecordFromPartition2IsRoutedToDlt() throws Exception {
        String eventId = UUID.randomUUID().toString();
        NotificationEvent invalidEvent = new NotificationEvent(
                eventId, "DEPOSIT", null,
                "Событие без логина",
                "accounts-service", null
        );

        double unknownFailedBefore = meterRegistry.counter("bank.notification.failed", "login", "unknown").count();

        kafkaTemplate.send("bank.notifications", 2, "bad", invalidEvent).get();

        Map<String, Object> consumerProps = KafkaTestUtils.consumerProps(
                "dlt-test-group", "false", embeddedKafka);
        consumerProps.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        consumerProps.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        Consumer<String, String> dltConsumer = new KafkaConsumer<>(consumerProps);
        dltConsumer.subscribe(List.of("bank.notifications.DLT"));

        ConsumerRecord<String, String> dltRecord = null;
        long deadline = System.currentTimeMillis() + 20_000;
        while (System.currentTimeMillis() < deadline && dltRecord == null) {
            ConsumerRecords<String, String> records = dltConsumer.poll(Duration.ofMillis(500));
            for (ConsumerRecord<String, String> record : records) {
                if (record.value() != null && record.value().contains(eventId)) {
                    dltRecord = record;
                    break;
                }
            }
        }
        dltConsumer.close();

        assertThat(dltRecord).isNotNull();
        assertThat(dltRecord.value()).contains(eventId);
        assertThat(notificationRepository.count()).isZero();
        assertThat(meterRegistry.counter("bank.notification.failed", "login", "unknown").count())
                .isEqualTo(unknownFailedBefore + 1.0);
    }
}
