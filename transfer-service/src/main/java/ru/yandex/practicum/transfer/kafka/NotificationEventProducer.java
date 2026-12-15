package ru.yandex.practicum.transfer.kafka;

import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

/**
 * Продюсер событий уведомлений в топик Kafka {@code bank.notifications}.
 * Синхронный вызов {@code kafkaTemplate.send(...).get()} гарантирует,
 * что ошибка доставки пробрасывается в вызывающий поток.
 */
@Component
public class NotificationEventProducer {

    private static final String TOPIC = "bank.notifications";

    private final KafkaTemplate<String, Object> kafkaTemplate;

    /**
     * Создает продюсер событий уведомлений.
     *
     * @param kafkaTemplate шаблон для отправки в Kafka
     */
    public NotificationEventProducer(KafkaTemplate<String, Object> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    /**
     * Отправляет событие уведомления в Kafka.
     * Синхронный вызов с {@code .get()} гарантирует,
     * что ошибка доставки пробрасывается в вызывающий поток.
     *
     * @param event событие уведомления
     */
    public void send(NotificationEvent event) {
        try {
            kafkaTemplate.send(TOPIC, event.login(), event).get();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Отправка события в Kafka прервана", ex);
        } catch (Exception ex) {
            throw new IllegalStateException("Не удалось отправить событие в Kafka: " + ex.getMessage(), ex);
        }
    }
}
