package ru.yandex.practicum.notifications.config;

import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

/**
 * Конфигурация создания топиков Apache Kafka для сервиса уведомлений.
 * Явно создаёт топик уведомлений и топик мёртвых писем в брокере при запуске приложения.
 */
@Configuration
public class KafkaTopicConfig {

    private static final int PARTITIONS = 3;
    private static final int REPLICAS = 1;

    private final String notificationsTopic;

    /**
     * Создаёт конфигурацию топиков Kafka.
     *
     * @param notificationsTopic имя топика уведомлений из конфигурации
     */
    public KafkaTopicConfig(@Value("${app.kafka.notifications-topic:bank.notifications}") String notificationsTopic) {
        this.notificationsTopic = notificationsTopic;
    }

    /**
     * Регистрирует бин топика уведомлений в кластере Kafka.
     *
     * @return описание топика {@link NewTopic}
     */
    @Bean
    public NewTopic notificationsTopic() {
        return TopicBuilder.name(notificationsTopic)
                .partitions(PARTITIONS)
                .replicas(REPLICAS)
                .build();
    }

    /**
     * Регистрирует бин топика мёртвых писем (Dead Letter Queue) для сбойных сообщений уведомлений.
     *
     * @return описание DLT-топика {@link NewTopic}
     */
    @Bean
    public NewTopic notificationsDltTopic() {
        return TopicBuilder.name(notificationsTopic + ".DLT")
                .partitions(1)
                .replicas(1)
                .build();
    }
}
