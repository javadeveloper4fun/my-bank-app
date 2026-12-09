package ru.yandex.practicum.transfer.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;

/**
 * Запрос перевода средств.
 *
 * @param toLogin логин получателя
 * @param amount  сумма перевода
 */
public record TransferRequest(
        @NotBlank(message = "Логин получателя обязателен")
        String toLogin,
        @NotNull(message = "Сумма обязательна")
        @Positive(message = "Сумма должна быть больше нуля")
        BigDecimal amount) {
}
