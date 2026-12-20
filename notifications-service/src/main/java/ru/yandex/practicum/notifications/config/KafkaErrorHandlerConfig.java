package ru.yandex.practicum.notifications.config;

import io.micrometer.core.instrument.MeterRegistry;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.common.TopicPartition;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.CommonErrorHandler;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.FixedBackOff;
import ru.yandex.practicum.notifications.kafka.NotificationEvent;

/**
 * Конфигурация обработчика ошибок Kafka для реализации семантики at-least-once.
 * По истечении попыток обработки сообщения отправляются в Dead Letter Topic (DLT),
 * а не теряются.
 */
@Configuration
public class KafkaErrorHandlerConfig {

    private static final Logger LOG = LoggerFactory.getLogger(KafkaErrorHandlerConfig.class);
    private static final String METRIC_NOTIFICATION_FAILED = "bank.notification.failed";

    /**
     * Создаёт обработчик ошибок с механизмом Dead Letter Queue.
     *
     * @param kafkaTemplate шаблон для отправки сообщений в DLT
     * @param meterRegistry реестр метрик Micrometer
     * @return настроенный обработчик ошибок
     */
    @Bean
    public CommonErrorHandler errorHandler(KafkaTemplate<String, Object> kafkaTemplate,
                                           MeterRegistry meterRegistry) {
        DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(kafkaTemplate,
                (ConsumerRecord<?, ?> record, Exception ex) -> {
                    String login = extractLogin(record);
                    meterRegistry.counter(METRIC_NOTIFICATION_FAILED, "login", login).increment();
                    LOG.error("Ошибка обработки сообщения из топика {} для login={}. Отправка в DLT. Причина: {}",
                            record.topic(), login, ex.getMessage(), ex);
                    return new TopicPartition(record.topic() + ".DLT", -1);
                });

        // 1 начальная попытка + 2 повтора (всего 3) с интервалом 1 секунда
        FixedBackOff backOff = new FixedBackOff(1000L, 2);

        return new DefaultErrorHandler(recoverer, backOff);
    }

    private String extractLogin(ConsumerRecord<?, ?> record) {
        if (record.value() instanceof NotificationEvent event
                && event.login() != null
                && !event.login().isBlank()) {
            return event.login();
        }
        return "unknown";
    }
}
