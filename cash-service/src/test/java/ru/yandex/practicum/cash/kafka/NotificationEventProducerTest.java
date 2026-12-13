package ru.yandex.practicum.cash.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import org.springframework.test.annotation.DirtiesContext;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Интеграционный тест продюсера событий уведомлений cash-service через встроенный Kafka.
 */
@SpringBootTest
@EmbeddedKafka(topics = "bank.notifications", partitions = 3)
@DirtiesContext
class NotificationEventProducerTest {

    @Autowired
    private NotificationEventProducer producer;

    @Autowired
    private EmbeddedKafkaBroker embeddedKafka;

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    /**
     * Проверяет отправка события DEPOSIT в топик bank.notifications.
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

        assertThat(events).anyMatch(e ->
                "DEPOSIT".equals(e.eventType()) && "ivan".equals(e.login()) && "cash-service".equals(e.source()));
    }

    /**
     * Проверяет отправка события WITHDRAW в топик bank.notifications.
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

        assertThat(events).anyMatch(e ->
                "WITHDRAW".equals(e.eventType()) && "ivan".equals(e.login()) && "cash-service".equals(e.source()));
    }
}
