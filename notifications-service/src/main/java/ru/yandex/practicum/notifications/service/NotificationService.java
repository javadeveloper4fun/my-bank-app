package ru.yandex.practicum.notifications.service;

import java.time.LocalDateTime;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.yandex.practicum.notifications.domain.Notification;
import ru.yandex.practicum.notifications.dto.NotificationRequest;
import ru.yandex.practicum.notifications.repository.NotificationRepository;

/**
 * Сервис сохранения уведомлений.
 */
@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;

    /**
     * Создает сервис уведомлений.
     *
     * @param notificationRepository репозиторий уведомлений
     */
    public NotificationService(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    /**
     * Сохраняет уведомление.
     *
     * @param request запрос уведомления
     */
    @Transactional
    public void save(NotificationRequest request) {
        Notification notification = new Notification();
        notification.setLogin(request.login());
        notification.setEventType(request.eventType());
        notification.setMessage(request.message());
        notification.setCreatedAt(LocalDateTime.now());
        notificationRepository.save(notification);
    }
}
