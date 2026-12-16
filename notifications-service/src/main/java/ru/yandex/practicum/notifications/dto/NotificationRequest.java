package ru.yandex.practicum.notifications.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Запрос на создание уведомления.
 *
 * @param eventId   уникальный идентификатор события для идемпотентности
 * @param login     логин пользователя
 * @param eventType тип события
 * @param message   текст уведомления
 */
public record NotificationRequest(
        String eventId,
        @NotBlank(message = "Логин обязателен")
        String login,
        @NotBlank(message = "Тип события обязателен")
        String eventType,
        @NotBlank(message = "Сообщение обязательно")
        String message) {
}
