package ru.yandex.practicum.cash.dto;

import java.math.BigDecimal;

/**
 * Ответ операции наличных.
 *
 * @param balance обновлённый баланс
 */
public record CashResponse(BigDecimal balance) {
}
