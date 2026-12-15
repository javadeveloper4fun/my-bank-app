package ru.yandex.practicum.transfer.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import ru.yandex.practicum.transfer.client.AccountsClient;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Интеграционный тест отправки уведомлений transfer-service в Kafka.
 */
@SpringBootTest
@EmbeddedKafka(topics = "bank.notifications", partitions = 3)
@DirtiesContext
@TestPropertySource(properties = "app.outbox.scheduler.enabled=false")
class NotificationEventProducerTest {

    @Autowired
    private NotificationEventProducer producer;

    @Autowired
    private EmbeddedKafkaBroker embeddedKafka;

    @MockitoBean
    private AccountsClient accountsClient;

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    /**
     * Проверяет отправку двух событий TRANSFER (отправитель и получатель) в топик bank.notifications.
     */
    @Test
    void sendTransferEventsToKafka() throws Exception {
        NotificationEvent senderEvent = new NotificationEvent(
                null, "TRANSFER", "ivan",
                "Перевод 300 пользователю petr",
                "transfer-service", null
        );
        NotificationEvent recipientEvent = new NotificationEvent(
                null, "TRANSFER", "petr",
                "Получен перевод 300 от ivan",
                "transfer-service", null
        );

        producer.send(senderEvent);
        producer.send(recipientEvent);

        Map<String, Object> consumerProps = KafkaTestUtils.consumerProps("test-group-transfer", "false", embeddedKafka);
        org.apache.kafka.clients.consumer.Consumer<String, Object> consumer =
                new org.apache.kafka.clients.consumer.KafkaConsumer<>(consumerProps);
        consumer.subscribe(java.util.List.of("bank.notifications"));

        ConsumerRecords<String, Object> records = consumer.poll(Duration.ofSeconds(10));
        List<NotificationEvent> events = java.util.stream.StreamSupport.stream(
                records.records("bank.notifications").spliterator(), false)
                .map(r -> {
                    try {
                        return objectMapper.readValue(r.value().toString(), NotificationEvent.class);
                    } catch (Exception e) {
                        throw new RuntimeException(e);
                    }
                })
                .toList();

        consumer.close();

        assertThat(events).hasSize(2);
        assertThat(events).allMatch(e -> "TRANSFER".equals(e.eventType()));
        assertThat(events).allMatch(e -> "transfer-service".equals(e.source()));
        assertThat(events.stream().map(NotificationEvent::login).toList())
                .containsExactlyInAnyOrder("ivan", "petr");
    }
}
