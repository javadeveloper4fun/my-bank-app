package ru.yandex.practicum.accounts.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;

/**
 * Запрос на внутренний перевод между счетами.
 *
 * @param fromLogin логин отправителя
 * @param toLogin   логин получателя
 * @param amount    сумма перевода
 */
public record InternalTransferRequest(
        @NotBlank(message = "Логин отправителя обязателен")
        String fromLogin,
        @NotBlank(message = "Логин получателя обязателен")
        String toLogin,
        @NotNull(message = "Сумма обязательна")
        @Positive(message = "Сумма должна быть больше нуля")
        BigDecimal amount) {
}
