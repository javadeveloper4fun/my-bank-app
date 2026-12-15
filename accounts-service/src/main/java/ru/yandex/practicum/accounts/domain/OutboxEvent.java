package ru.yandex.practicum.accounts.domain;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.LocalDateTime;

/**
 * Событие исходящего уведомления в паттерне Transactional Outbox.
 */
@Entity
@Table(name = "outbox_event", schema = "accounts")
public class OutboxEvent {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "id")
    private Long id;

    @Column(name = "event_id", nullable = false, length = 64)
    private String eventId;

    @Column(name = "login", nullable = false)
    private String login;

    @Column(name = "event_type", nullable = false)
    private String eventType;

    @Column(name = "message", nullable = false, length = 1000)
    private String message;

    @Column(name = "sent", nullable = false)
    private boolean sent;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    /**
     * Возвращает идентификатор события.
     *
     * @return идентификатор
     */
    public Long getId() {
        return id;
    }

    /**
     * Устанавливает идентификатор события.
     *
     * @param id идентификатор
     */
    public void setId(Long id) {
        this.id = id;
    }

    /**
     * Возвращает идентификатор события для Kafka.
     *
     * @return идентификатор события
     */
    public String getEventId() {
        return eventId;
    }

    /**
     * Устанавливает идентификатор события для Kafka.
     *
     * @param eventId идентификатор события
     */
    public void setEventId(String eventId) {
        this.eventId = eventId;
    }

    /**
     * Возвращает логин пользователя.
     *
     * @return логин
     */
    public String getLogin() {
        return login;
    }

    /**
     * Устанавливает логин пользователя.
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
     * Возвращает сообщение события.
     *
     * @return сообщение
     */
    public String getMessage() {
        return message;
    }

    /**
     * Устанавливает сообщение события.
     *
     * @param message сообщение
     */
    public void setMessage(String message) {
        this.message = message;
    }

    /**
     * Возвращает признак отправки события.
     *
     * @return true, если событие отправлено
     */
    public boolean isSent() {
        return sent;
    }

    /**
     * Устанавливает признак отправки события.
     *
     * @param sent признак отправки
     */
    public void setSent(boolean sent) {
        this.sent = sent;
    }

    /**
     * Возвращает дату создания события.
     *
     * @return дата создания
     */
    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    /**
     * Устанавливает дату создания события.
     *
     * @param createdAt дата создания
     */
    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
