package ru.yandex.practicum.accounts.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * DTO профиля пользователя.
 *
 * @param login    логин
 * @param name     имя
 * @param birthDate дата рождения
 * @param balance  баланс
 */
public record AccountDto(String login, String name, LocalDate birthDate, BigDecimal balance) {
}
