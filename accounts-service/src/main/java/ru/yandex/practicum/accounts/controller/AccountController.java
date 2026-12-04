package ru.yandex.practicum.accounts.controller;

import java.math.BigDecimal;
import java.util.List;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.yandex.practicum.accounts.dto.AccountDto;
import ru.yandex.practicum.accounts.dto.ErrorDto;
import ru.yandex.practicum.accounts.dto.OthersAccountDto;
import ru.yandex.practicum.accounts.dto.UpdateProfileRequest;
import ru.yandex.practicum.accounts.service.AccountService;

/**
 * Контроллер для управления профилями и счетами пользователей.
 */
@RestController
@RequestMapping("/api/accounts")
@Validated
public class AccountController {

    private final AccountService accountService;

    public AccountController(AccountService accountService) {
        this.accountService = accountService;
    }

    /**
     * Возвращает профиль текущего пользователя.
     *
     * @param jwt токен текущего пользователя
     * @return DTO профиля
     */
    @GetMapping("/me")
    @PreAuthorize("hasRole('USER')")
    public ResponseEntity<AccountDto> me(@AuthenticationPrincipal Jwt jwt) {
        String login = jwt.getClaimAsString("preferred_username");
        return ResponseEntity.ok(accountService.getProfile(login));
    }

    /**
     * Обновляет профиль текущего пользователя.
     *
     * @param jwt      токен текущего пользователя
     * @param request  новые данные профиля
     * @return обновлённый DTO профиля
     */
    @PutMapping("/me")
    @PreAuthorize("hasRole('USER')")
    public ResponseEntity<AccountDto> updateMe(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody UpdateProfileRequest request) {
        String login = jwt.getClaimAsString("preferred_username");
        return ResponseEntity.ok(accountService.updateProfile(login, request));
    }

    /**
     * Возвращает список остальных аккаунтов для перевода (без балансов).
     *
     * @param jwt токен текущего пользователя
     * @return список DTO остальных аккаунтов
     */
    @GetMapping("/others")
    @PreAuthorize("hasRole('USER')")
    public ResponseEntity<List<OthersAccountDto>> others(@AuthenticationPrincipal Jwt jwt) {
        String login = jwt.getClaimAsString("preferred_username");
        return ResponseEntity.ok(accountService.getOthers(login));
    }

    /**
     * Внутреннее пополнение счёта (только для доверенных сервисов).
     *
     * @param login  логин пользователя
     * @param amount сумма пополнения
     * @return обновлённый баланс
     */
    @PostMapping("/internal/deposit")
    @PreAuthorize("hasRole('SERVICE') and hasRole('ACCOUNTS_WRITE')")
    public ResponseEntity<BigDecimal> internalDeposit(
            @RequestParam String login,
            @RequestParam BigDecimal amount) {
        return ResponseEntity.ok(accountService.deposit(login, amount));
    }
}
