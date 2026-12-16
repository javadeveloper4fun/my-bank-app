package ru.yandex.practicum.notifications.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/**
 * Сущность уведомления пользователя.
 */
@Entity
@Table(name = "notification")
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "event_id", unique = true, length = 64)
    private String eventId;

    @Column(nullable = false)
    private String login;

    @Column(name = "event_type", nullable = false)
    private String eventType;

    @Column(nullable = false, length = 1000)
    private String message;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    /**
     * Возвращает идентификатор.
     *
     * @return идентификатор
     */
    public Long getId() {
        return id;
    }

    /**
     * Возвращает идентификатор события из Kafka.
     *
     * @return идентификатор события
     */
    public String getEventId() {
        return eventId;
    }

    /**
     * Устанавливает идентификатор события из Kafka.
     *
     * @param eventId идентификатор события
     */
    public void setEventId(String eventId) {
        this.eventId = eventId;
    }

    /**
     * Возвращает логин.
     *
     * @return логин
     */
    public String getLogin() {
        return login;
    }

    /**
     * Устанавливает логин.
     *
     * @param login логин
     */
    public void setLogin(String login) {
        this.login = login;
    }

    /**
     * Возвращает тип события.
     *
     * @return тип события
     */
    public String getEventType() {
        return eventType;
    }

    /**
     * Устанавливает тип события.
     *
     * @param eventType тип события
     */
    public void setEventType(String eventType) {
        this.eventType = eventType;
    }

    /**
     * Возвращает сообщение.
     *
     * @return сообщение
     */
    public String getMessage() {
        return message;
    }

    /**
     * Устанавливает сообщение.
     *
     * @param message сообщение
     */
    public void setMessage(String message) {
        this.message = message;
    }

    /**
     * Возвращает дату создания.
     *
     * @return дата создания
     */
    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    /**
     * Устанавливает дату создания.
     *
     * @param createdAt дата создания
     */
    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
