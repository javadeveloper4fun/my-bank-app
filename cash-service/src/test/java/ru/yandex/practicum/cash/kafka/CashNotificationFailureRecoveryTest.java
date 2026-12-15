package ru.yandex.practicum.cash.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.stream.StreamSupport;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import ru.yandex.practicum.cash.client.AccountsClient;
import ru.yandex.practicum.cash.domain.OutboxEvent;
import ru.yandex.practicum.cash.repository.OutboxRepository;
import ru.yandex.practicum.cash.service.CashService;
import ru.yandex.practicum.cash.service.OutboxScheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Проверка сценария: денежная операция завершается успешно,
 * даже если доставка уведомления в Kafka временно не удаётся.
 * После восстановления Kafka уведомление доходит через Outbox без повторного списания.
 */
@SpringBootTest
@EmbeddedKafka(topics = "bank.notifications", partitions = 3)
@DirtiesContext
@TestPropertySource(properties = "app.outbox.scheduler.enabled=false")
class CashNotificationFailureRecoveryTest {

    @Autowired
    private CashService cashService;

    @MockitoBean
    private AccountsClient accountsClient;

    @MockitoSpyBean
    private NotificationEventProducer notificationEventProducer;

    @Autowired
    private OutboxRepository outboxRepository;

    @Autowired
    private OutboxScheduler outboxScheduler;

    @Autowired
    private EmbeddedKafkaBroker embeddedKafka;

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    @BeforeEach
    void setUp() {
        outboxRepository.deleteAll();
    }

    /**
     * Сценарий: депозит 300 для ivan. Отправка в Kafka падает. Денежная операция не откатывается.
     * После восстановления Kafka уведомление доставляется реальным продюсером без повторного депозита.
     */
    @Test
    void depositSucceedsAndNotificationDeliveredAfterRecovery() throws Exception {
        when(accountsClient.deposit("ivan", BigDecimal.valueOf(300))).thenReturn(BigDecimal.valueOf(1300));

        doAnswer(invocation -> {
            throw new IllegalStateException("Kafka unavailable");
        }).when(notificationEventProducer).send(any(NotificationEvent.class));

        assertThatCode(() -> cashService.deposit("ivan", BigDecimal.valueOf(300)))
                .doesNotThrowAnyException();

        verify(accountsClient, times(1)).deposit("ivan", BigDecimal.valueOf(300));

        List<OutboxEvent> unsent = outboxRepository.findBySentFalseOrderByIdAsc();
        assertThat(unsent).hasSize(1);
        assertThat(unsent.get(0).getLogin()).isEqualTo("ivan");
        assertThat(unsent.get(0).getEventType()).isEqualTo("DEPOSIT");
        assertThat(unsent.get(0).isSent()).isFalse();

        // Сбрасываем spy — далее используется реальный NotificationEventProducer.send()
        reset(notificationEventProducer);
        outboxScheduler.sendOutboxEvents();

        assertThat(outboxRepository.findBySentFalseOrderByIdAsc()).isEmpty();

        List<String> loginsInKafka = readLoginsFromKafka("bank.notifications", 10, "test-group-cash-1");
        assertThat(loginsInKafka).containsExactly("ivan");

        verify(accountsClient, times(1)).deposit("ivan", BigDecimal.valueOf(300));
    }

    @SuppressWarnings("unchecked")
    private List<String> readLoginsFromKafka(String topic, int timeoutSeconds, String groupId) throws Exception {
        Map<String, Object> props = KafkaTestUtils.consumerProps(groupId, "false", embeddedKafka);
        Consumer<String, String> consumer = new KafkaConsumer<>(props);
        consumer.subscribe(List.of(topic));

        ConsumerRecords<String, String> records = consumer.poll(Duration.ofSeconds(timeoutSeconds));
        consumer.close();

        return StreamSupport.stream(records.records(topic).spliterator(), false)
                .map(record -> {
                    try {
                        return objectMapper.readValue(record.value(), NotificationEvent.class).login();
                    } catch (Exception e) {
                        throw new RuntimeException(e);
                    }
                })
                .toList();
    }
}
