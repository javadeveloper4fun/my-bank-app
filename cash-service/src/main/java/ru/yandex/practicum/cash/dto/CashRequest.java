package ru.yandex.practicum.cash.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;
import ru.yandex.practicum.cash.model.CashAction;

/**
 * Запрос операции наличных из UI.
 *
 * @param action действие PUT/GET
 * @param amount сумма операции
 */
public record CashRequest(
        @NotNull(message = "Действие обязательно")
        CashAction action,
        @NotNull(message = "Сумма обязательна")
        @Positive(message = "Сумма должна быть больше нуля")
        BigDecimal amount) {
}
