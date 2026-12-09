package ru.yandex.practicum.accounts.dto;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;

/**
 * Запрос на обновление профиля.
 *
 * @param name      имя
 * @param birthDate дата рождения
 */
public record UpdateProfileRequest(
        @NotNull(message = "Имя обязательно") String name,
        @NotNull(message = "Дата рождения обязательна") LocalDate birthDate
) {
}
