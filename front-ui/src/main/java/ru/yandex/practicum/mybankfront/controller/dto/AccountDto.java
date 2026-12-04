package ru.yandex.practicum.mybankfront.controller.dto;

/**
 * DTO аккаунта получателя для списка переводов.
 *
 * @param login логин пользователя
 * @param name  отображаемое имя
 */
public record AccountDto(String login, String name) {
}
