package ru.yandex.practicum.accounts.controller;

import java.util.Map;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Контроллер-заглушка для проверки маршрутизации и ролей в Срезе 1.
 */
@RestController
@RequestMapping("/api/accounts")
public class AccountStubController {

    /**
     * Возвращает профиль текущего пользователя (заглушка).
     *
     * @param jwt токен текущего пользователя
     * @return данные профиля
     */
    @GetMapping("/me")
    @PreAuthorize("hasRole('USER')")
    public Map<String, Object> me(@AuthenticationPrincipal Jwt jwt) {
        String login = jwt.getClaimAsString("preferred_username");
        return Map.of("login", login != null ? login : "unknown", "balance", 0);
    }

    /**
     * Внутренний эндпоинт пополнения счёта (только для доверенных сервисов).
     *
     * @param body тело запроса
     * @return статус операции
     */
    @PostMapping("/internal/deposit")
    @PreAuthorize("hasRole('SERVICE') and hasRole('ACCOUNTS_WRITE')")
    public Map<String, Object> internalDeposit(@RequestBody Map<String, Object> body) {
        return Map.of("status", "OK");
    }
}
