package ru.yandex.practicum.notifications.dto;

import jakarta.validation.constraints.NotBlank;

/**
 * Запрос на создание уведомления.
 *
 * @param login     логин пользователя
 * @param eventType тип события
 * @param message   текст уведомления
 */
public record NotificationRequest(
        @NotBlank(message = "Логин обязателен")
        String login,
        @NotBlank(message = "Тип события обязателен")
        String eventType,
        @NotBlank(message = "Сообщение обязательно")
        String message) {
}
