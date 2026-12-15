package ru.yandex.practicum.accounts.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Интеграционный тест продюсера событий уведомлений accounts-service через встроенный Kafka.
 */
@SpringBootTest
@ActiveProfiles("test")
@EmbeddedKafka(topics = "bank.notifications", partitions = 3)
@DirtiesContext
class NotificationEventProducerTest {

    @Autowired
    private NotificationEventProducer producer;

    @Autowired
    private EmbeddedKafkaBroker embeddedKafka;

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    /**
     * Проверяет отправку события в топик bank.notifications и его получение обратно.
     */
    @Test
    void sendEventToKafka() throws Exception {
        NotificationEvent event = new NotificationEvent(
                null, "PROFILE_UPDATE", "ivan",
                "Профиль обновлен для пользователя ivan",
                "accounts-service", null
        );

        producer.send(event);

        Map<String, Object> consumerProps = KafkaTestUtils.consumerProps("test-group", "false", embeddedKafka);
        org.apache.kafka.clients.consumer.Consumer<String, Object> consumer =
                new org.apache.kafka.clients.consumer.KafkaConsumer<>(consumerProps);
        consumer.subscribe(java.util.List.of("bank.notifications"));

        ConsumerRecord<String, Object> record = KafkaTestUtils.getSingleRecord(consumer, "bank.notifications");

        String json = record.value().toString();
        NotificationEvent received = objectMapper.readValue(json, NotificationEvent.class);
        assertThat(received.eventType()).isEqualTo("PROFILE_UPDATE");
        assertThat(received.login()).isEqualTo("ivan");
        assertThat(received.source()).isEqualTo("accounts-service");

        consumer.close();
    }
}
