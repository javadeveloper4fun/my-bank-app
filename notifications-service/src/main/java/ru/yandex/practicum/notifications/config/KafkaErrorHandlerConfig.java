package ru.yandex.practicum.notifications.config;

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

/**
 * Конфигурация обработчика ошибок Kafka для реализации семантики at-least-once.
 * При исчерпании попыток обработки сообщение отправляется в Dead Letter Topic (DLT),
 * а не теряется.
 */
@Configuration
public class KafkaErrorHandlerConfig {

    private static final Logger LOG = LoggerFactory.getLogger(KafkaErrorHandlerConfig.class);

    /**
     * Создаёт обработчик ошибок с механизмом Dead Letter Queue.
     *
     * @param kafkaTemplate шаблон для отправки сообщений в DLT
     * @return настроенный обработчик ошибок
     */
    @Bean
    public CommonErrorHandler errorHandler(KafkaTemplate<String, Object> kafkaTemplate) {
        DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(kafkaTemplate,
                (ConsumerRecord<?, ?> record, Exception ex) -> {
                    LOG.error("Ошибка обработки сообщения из топика {}. Отправка в DLT. Причина: {}",
                            record.topic(), ex.getMessage());
                    return new TopicPartition(record.topic() + ".DLT", record.partition());
                });

        // 1 начальная попытка + 2 ретрая (всего 3) с интервалом 1 секунда
        FixedBackOff backOff = new FixedBackOff(1000L, 2);

        return new DefaultErrorHandler(recoverer, backOff);
    }
}
