package ru.yandex.practicum.mybankfront.controller.dto;

/**
 * Действие над счётом: пополнение (PUT) или снятие (GET).
 */
public enum CashAction {
    /**
     * Пополнение счёта.
     */
    PUT,

    /**
     * Снятие средств со счёта.
     */
    GET
}
