package ru.yandex.practicum.accounts.dto;

/**
 * DTO аккаунта получателя для списка переводов (без баланса).
 *
 * @param login логин
 * @param name  имя
 */
public record OthersAccountDto(String login, String name) {
}
