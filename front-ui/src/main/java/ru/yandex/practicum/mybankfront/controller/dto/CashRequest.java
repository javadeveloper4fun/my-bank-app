package ru.yandex.practicum.mybankfront.controller.dto;

import java.math.BigDecimal;

/**
 * Запрос операции наличных.
 *
 * @param action действие PUT/GET
 * @param amount сумма
 */
public record CashRequest(String action, BigDecimal amount) {
}
