package ru.yandex.practicum.cash.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;

/**
 * Запрос операции с суммой.
 *
 * @param amount сумма операции
 */
public record AmountRequest(
        @NotNull(message = "Сумма обязательна")
        @Positive(message = "Сумма должна быть больше нуля")
        BigDecimal amount) {
}
