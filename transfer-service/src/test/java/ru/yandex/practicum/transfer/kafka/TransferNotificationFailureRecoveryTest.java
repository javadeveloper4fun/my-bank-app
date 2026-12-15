package ru.yandex.practicum.transfer.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.StreamSupport;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.TestPropertySource;
import ru.yandex.practicum.transfer.client.AccountsClient;
import ru.yandex.practicum.transfer.domain.OutboxEvent;
import ru.yandex.practicum.transfer.repository.OutboxRepository;
import ru.yandex.practicum.transfer.service.OutboxScheduler;
import ru.yandex.practicum.transfer.service.TransferService;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/**
 * Проверка сценария из ревью: денежная операция завершается успешно,
 * даже если доставка уведомления в Kafka для одного из получателей временно не удаётся.
 * После восстановления Kafka уведомления доходят через Outbox без повторного списания.
 */
@SpringBootTest
@EmbeddedKafka(topics = "bank.notifications", partitions = 3)
@DirtiesContext
@TestPropertySource(properties = "app.outbox.scheduler.enabled=false")
class TransferNotificationFailureRecoveryTest {

    @Autowired
    private TransferService transferService;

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
     * Сценарий: перевод 300 от ivan к petr. Первое уведомление (ivan) успешно уходит
     * в Kafka, второе (petr) падает с ошибкой. Денежная операция не откатывается.
     * После восстановления Kafka оба уведомления доходят реальным продюсером без повторного списания.
     */
    @Test
    void transferSucceedsAndNotificationsDeliveredAfterRecovery() throws Exception {
        doNothing().when(accountsClient).transfer("ivan", "petr", BigDecimal.valueOf(300));

        AtomicBoolean firstCall = new AtomicBoolean(true);
        doAnswer(invocation -> {
            if (firstCall.getAndSet(false)) {
                return invocation.callRealMethod();
            }
            throw new IllegalStateException("Kafka unavailable");
        }).when(notificationEventProducer).send(any());

        assertThatCode(() -> transferService.transfer("ivan", "petr", BigDecimal.valueOf(300)))
                .doesNotThrowAnyException();

        verify(accountsClient, times(1)).transfer("ivan", "petr", BigDecimal.valueOf(300));

        // Первая попытка отправки: ivan уходит в Kafka, petr падает
        outboxScheduler.sendOutboxEvents();

        List<OutboxEvent> unsent = outboxRepository.findBySentFalseOrderByIdAsc();
        assertThat(unsent).hasSize(1);
        assertThat(unsent.get(0).getLogin()).isEqualTo("petr");
        assertThat(unsent.get(0).isSent()).isFalse();

        List<String> loginsInKafka = readLoginsFromKafka("bank.notifications", 5, "test-group-transfer-1");
        assertThat(loginsInKafka).containsExactly("ivan");

        // Сбрасываем spy — далее используется реальный NotificationEventProducer.send()
        reset(notificationEventProducer);
        outboxScheduler.sendOutboxEvents();

        assertThat(outboxRepository.findBySentFalseOrderByIdAsc()).isEmpty();

        List<String> allLogins = readLoginsFromKafka("bank.notifications", 10, "test-group-transfer-2");
        assertThat(allLogins).containsExactlyInAnyOrder("ivan", "petr");

        verify(accountsClient, times(1)).transfer("ivan", "petr", BigDecimal.valueOf(300));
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
