package ru.yandex.practicum.accounts.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;

/**
 * Запрос на изменение баланса счета.
 *
 * @param login  логин пользователя
 * @param amount сумма операции
 */
public record BalanceChangeRequest(
        @NotBlank(message = "Логин обязателен")
        String login,
        @NotNull(message = "Сумма обязательна")
        @Positive(message = "Сумма должна быть больше нуля")
        BigDecimal amount) {
}
