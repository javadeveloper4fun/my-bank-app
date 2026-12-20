package ru.yandex.practicum.accounts.kafka;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import io.micrometer.core.instrument.MeterRegistry;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.StreamSupport;
import org.apache.kafka.clients.consumer.Consumer;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.kafka.test.EmbeddedKafkaBroker;
import org.springframework.kafka.test.context.EmbeddedKafka;
import org.springframework.kafka.test.utils.KafkaTestUtils;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import ru.yandex.practicum.accounts.domain.Account;
import ru.yandex.practicum.accounts.domain.OutboxEvent;
import ru.yandex.practicum.accounts.repository.AccountRepository;
import ru.yandex.practicum.accounts.repository.OutboxRepository;
import ru.yandex.practicum.accounts.service.AccountService;
import ru.yandex.practicum.accounts.service.OutboxScheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.reset;

/**
 * Сквозной тест с реальным изменением балансов в БД и Transactional Outbox accounts-service:
 * перевод 300 от ivan (1000) к petr (500) со сбоем публикации уведомления для petr.
 *
 * <p>Проверяет:
 * <ul>
 *     <li>Перевод завершается успешно без исключения.</li>
 *     <li>Баланс ivan становится 700.00, баланс petr - 800.00 (идемпотентно).</li>
 *     <li>Первое уведомление (ivan) уходит в Kafka, второе (petr) остаётся в outbox_event с sent=false.</li>
 *     <li>После восстановления Kafka оба уведомления уходят, балансы остаются 700.00 и 800.00.</li>
 * </ul>
 */
@SpringBootTest
@ActiveProfiles("test")
@EmbeddedKafka(topics = "bank.notifications", partitions = 3)
@DirtiesContext
class TransferNotificationFailureRecoveryTest {

    @Autowired
    private AccountService accountService;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private OutboxRepository outboxRepository;

    @Autowired
    private OutboxScheduler outboxScheduler;

    @Autowired
    private MeterRegistry meterRegistry;

    @MockitoSpyBean
    private NotificationEventProducer notificationEventProducer;

    @Autowired
    private EmbeddedKafkaBroker embeddedKafka;

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    /**
     * Готовит аккаунты ivan (1000.00) и petr (500.00) и очищает outbox.
     */
    @BeforeEach
    void setUp() {
        outboxRepository.deleteAll();
        accountRepository.deleteAll();

        Account ivan = new Account();
        ivan.setLogin("ivan");
        ivan.setName("Иван Иванов");
        ivan.setBirthDate(LocalDate.of(2000, 1, 1));
        ivan.setBalance(new BigDecimal("1000.00"));
        accountRepository.save(ivan);

        Account petr = new Account();
        petr.setLogin("petr");
        petr.setName("Пётр Петров");
        petr.setBirthDate(LocalDate.of(1995, 5, 5));
        petr.setBalance(new BigDecimal("500.00"));
        accountRepository.save(petr);
    }

    /**
     * Проверяет перевод 300 от ivan к petr, падение второго уведомления
     * и доставку обоих уведомлений после восстановления Kafka.
     *
     * @throws Exception при ошибке чтения из тестовой Kafka
     */
    @Test
    void transferUpdatesBalancesOnceAndDeliversBothNotificationsAfterRecovery() throws Exception {
        AtomicBoolean firstCall = new AtomicBoolean(true);
        doAnswer(invocation -> {
            if (firstCall.getAndSet(false)) {
                return invocation.callRealMethod();
            }
            throw new IllegalStateException("Kafka unavailable");
        }).when(notificationEventProducer).send(any());

        assertThatCode(() -> accountService.transfer("ivan", "petr", new BigDecimal("300.00")))
                .doesNotThrowAnyException();

        assertThat(accountRepository.findByLogin("ivan").orElseThrow().getBalance())
                .isEqualByComparingTo("700.00");
        assertThat(accountRepository.findByLogin("petr").orElseThrow().getBalance())
                .isEqualByComparingTo("800.00");

        double petrFailedBefore = meterRegistry.counter("bank.notification.failed", "login", "petr").count();
        double ivanFailedBefore = meterRegistry.counter("bank.notification.failed", "login", "ivan").count();

        outboxScheduler.sendOutboxEvents();

        assertThat(meterRegistry.counter("bank.notification.failed", "login", "petr").count())
                .isEqualTo(petrFailedBefore + 1.0);
        assertThat(meterRegistry.counter("bank.notification.failed", "login", "ivan").count())
                .isEqualTo(ivanFailedBefore);

        List<OutboxEvent> unsent = outboxRepository.findBySentFalseOrderByIdAsc();
        assertThat(unsent).hasSize(1);
        assertThat(unsent.get(0).getLogin()).isEqualTo("petr");

        List<String> loginsAfterFailure = readLoginsFromKafka("bank.notifications", 10, "accounts-recovery-1");
        assertThat(loginsAfterFailure).containsExactly("ivan");

        reset(notificationEventProducer);
        outboxScheduler.sendOutboxEvents();

        assertThat(outboxRepository.findBySentFalseOrderByIdAsc()).isEmpty();

        List<String> allLogins = readLoginsFromKafka("bank.notifications", 10, "accounts-recovery-2");
        assertThat(allLogins).containsExactlyInAnyOrder("ivan", "petr");

        assertThat(accountRepository.findByLogin("ivan").orElseThrow().getBalance())
                .isEqualByComparingTo("700.00");
        assertThat(accountRepository.findByLogin("petr").orElseThrow().getBalance())
                .isEqualByComparingTo("800.00");
    }

    private List<String> readLoginsFromKafka(String topic, int timeoutSeconds, String groupId) throws Exception {
        Map<String, Object> props = KafkaTestUtils.consumerProps(groupId, "false", embeddedKafka);
        props.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
        props.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class);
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
