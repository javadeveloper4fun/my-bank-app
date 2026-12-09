package ru.yandex.practicum.mybankfront.controller.dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * DTO профиля пользователя из бэкенда.
 *
 * @param login    логин
 * @param name     имя
 * @param birthDate дата рождения
 * @param balance  баланс
 */
public record ProfileDto(String login, String name, LocalDate birthDate, BigDecimal balance) {
}
