package ru.yandex.practicum.notifications.service;

import java.time.LocalDateTime;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import ru.yandex.practicum.notifications.domain.Notification;
import ru.yandex.practicum.notifications.dto.NotificationRequest;
import ru.yandex.practicum.notifications.repository.NotificationRepository;

/**
 * Сервис идемпотентного сохранения уведомлений.
 */
@Service
public class NotificationService {

    private static final Logger LOG = LoggerFactory.getLogger(NotificationService.class);

    private final NotificationRepository notificationRepository;

    /**
     * Создаёт сервис уведомлений.
     *
     * @param notificationRepository репозиторий уведомлений
     */
    public NotificationService(NotificationRepository notificationRepository) {
        this.notificationRepository = notificationRepository;
    }

    /**
     * Идемпотентно сохраняет уведомление по {@code eventId}.
     * Повторная вставка события с тем же {@code eventId} игнорируется.
     *
     * @param request запрос уведомления
     */
    public void save(NotificationRequest request) {
        if (request.eventId() != null && notificationRepository.existsByEventId(request.eventId())) {
            LOG.info("Дубликат события eventId={} пропущен", request.eventId());
            return;
        }
        try {
            Notification notification = new Notification();
            notification.setEventId(request.eventId());
            notification.setLogin(request.login());
            notification.setEventType(request.eventType());
            notification.setMessage(request.message());
            notification.setCreatedAt(LocalDateTime.now());
            notificationRepository.saveAndFlush(notification);
            LOG.info("Уведомление сохранено: eventId={}, login={}, type={}",
                    request.eventId(), request.login(), request.eventType());
        } catch (DataIntegrityViolationException ex) {
            if (request.eventId() != null && notificationRepository.existsByEventId(request.eventId())) {
                LOG.info("Конкурентный дубликат события eventId={} пропущен", request.eventId());
                return;
            }
            throw ex;
        }
    }
}
