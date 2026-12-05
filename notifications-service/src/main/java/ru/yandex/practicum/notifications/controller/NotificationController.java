package ru.yandex.practicum.notifications.controller;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.yandex.practicum.notifications.dto.NotificationRequest;
import ru.yandex.practicum.notifications.service.NotificationService;

/**
 * Контроллер уведомлений.
 */
@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    /**
     * Создает контроллер уведомлений.
     *
     * @param notificationService сервис уведомлений
     */
    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    /**
     * Сохраняет уведомление.
     *
     * @param request запрос уведомления
     * @return пустой успешный ответ
     */
    @PostMapping
    @PreAuthorize("hasRole('SERVICE') and hasRole('NOTIFICATIONS_WRITE')")
    public ResponseEntity<Void> create(@Valid @RequestBody NotificationRequest request) {
        notificationService.save(request);
        return ResponseEntity.ok().build();
    }
}
