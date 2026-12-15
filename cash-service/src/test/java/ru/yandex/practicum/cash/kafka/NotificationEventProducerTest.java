package ru.yandex.practicum.cash.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import ru.yandex.practicum.cash.client.AccountsClient;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Интеграционный тест отправки уведомлений cash-service в Kafka.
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
     * Проверяет отправку события DEPOSIT в топик bank.notifications.
     */
    @Test
    void sendDepositEventToKafka() throws Exception {
        NotificationEvent event = new NotificationEvent(
                null, "DEPOSIT", "ivan",
                "Пополнение на сумму 300",
                "cash-service", null
        );

        producer.send(event);

        Map<String, Object> consumerProps = KafkaTestUtils.consumerProps("test-group-deposit", "false", embeddedKafka);
        Consumer<String, Object> consumer = new KafkaConsumer<>(consumerProps);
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

        assertThat(events).anyMatch(e ->
                "DEPOSIT".equals(e.eventType()) && "ivan".equals(e.login()) && "cash-service".equals(e.source()));
    }

    /**
     * Проверяет отправку события WITHDRAW в топик bank.notifications.
     */
    @Test
    void sendWithdrawEventToKafka() throws Exception {
        NotificationEvent event = new NotificationEvent(
                null, "WITHDRAW", "ivan",
                "Снятие на сумму 100",
                "cash-service", null
        );

        producer.send(event);

        Map<String, Object> consumerProps = KafkaTestUtils.consumerProps("test-group-withdraw", "false", embeddedKafka);
        Consumer<String, Object> consumer = new KafkaConsumer<>(consumerProps);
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

        assertThat(events).anyMatch(e ->
                "WITHDRAW".equals(e.eventType()) && "ivan".equals(e.login()) && "cash-service".equals(e.source()));
    }
}
