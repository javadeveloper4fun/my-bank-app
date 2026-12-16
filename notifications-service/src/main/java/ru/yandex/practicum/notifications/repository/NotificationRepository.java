package ru.yandex.practicum.notifications.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.yandex.practicum.notifications.domain.Notification;

/**
 * Репозиторий уведомлений.
 */
public interface NotificationRepository extends JpaRepository<Notification, Long> {

    /**
     * Проверяет существование уведомления по идентификатору события.
     *
     * @param eventId идентификатор события
     * @return true, если событие уже сохранено
     */
    boolean existsByEventId(String eventId);
}
