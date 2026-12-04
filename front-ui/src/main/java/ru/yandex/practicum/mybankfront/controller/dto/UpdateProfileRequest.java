package ru.yandex.practicum.mybankfront.controller.dto;

import java.time.LocalDate;

/**
 * Запрос на обновление профиля.
 *
 * @param name      имя
 * @param birthDate дата рождения
 */
public record UpdateProfileRequest(String name, LocalDate birthDate) {
}
