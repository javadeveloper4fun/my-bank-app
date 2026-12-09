package ru.yandex.practicum.mybankfront.controller.dto;

import java.math.BigDecimal;

/**
 * Запрос перевода.
 *
 * @param toLogin логин получателя
 * @param amount  сумма
 */
public record TransferRequest(String toLogin, BigDecimal amount) {
}
