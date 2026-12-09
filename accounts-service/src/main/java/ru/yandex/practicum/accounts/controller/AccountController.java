package ru.yandex.practicum.accounts.controller;

import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.yandex.practicum.accounts.dto.AccountDto;
import ru.yandex.practicum.accounts.dto.BalanceChangeRequest;
import ru.yandex.practicum.accounts.dto.InternalTransferRequest;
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

    /**
     * Создает контроллер аккаунтов.
     *
     * @param accountService сервис аккаунтов
     */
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
        return ResponseEntity.ok(accountService.getProfile(extractLogin(jwt)));
    }

    /**
     * Обновляет профиль текущего пользователя.
     *
     * @param jwt     токен текущего пользователя
     * @param request новые данные профиля
     * @return обновлённый DTO профиля
     */
    @PutMapping("/me")
    @PreAuthorize("hasRole('USER')")
    public ResponseEntity<AccountDto> updateMe(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody UpdateProfileRequest request) {
        return ResponseEntity.ok(accountService.updateProfile(extractLogin(jwt), request));
    }

    /**
     * Возвращает список остальных пользователей для переводов.
     *
     * @param jwt токен текущего пользователя
     * @return список DTO получателей
     */
    @GetMapping("/others")
    @PreAuthorize("hasRole('USER')")
    public ResponseEntity<List<OthersAccountDto>> others(@AuthenticationPrincipal Jwt jwt) {
        return ResponseEntity.ok(accountService.getOthers(extractLogin(jwt)));
    }

    /**
     * Внутреннее пополнение счета.
     *
     * @param request запрос пополнения
     * @return обновлённый баланс
     */
    @PostMapping("/internal/deposit")
    @PreAuthorize("hasRole('SERVICE') and hasRole('ACCOUNTS_WRITE')")
    public ResponseEntity<BigDecimal> internalDeposit(@Valid @RequestBody BalanceChangeRequest request) {
        return ResponseEntity.ok(accountService.deposit(request.login(), request.amount()));
    }

    /**
     * Внутреннее снятие средств со счета.
     *
     * @param request запрос снятия
     * @return обновлённый баланс
     */
    @PostMapping("/internal/withdraw")
    @PreAuthorize("hasRole('SERVICE') and hasRole('ACCOUNTS_WRITE')")
    public ResponseEntity<BigDecimal> internalWithdraw(@Valid @RequestBody BalanceChangeRequest request) {
        return ResponseEntity.ok(accountService.withdraw(request.login(), request.amount()));
    }

    /**
     * Внутренний перевод между счетами.
     *
     * @param request запрос перевода
     * @return пустой успешный ответ
     */
    @PostMapping("/internal/transfer")
    @PreAuthorize("hasRole('SERVICE') and hasRole('ACCOUNTS_WRITE')")
    public ResponseEntity<Void> internalTransfer(@Valid @RequestBody InternalTransferRequest request) {
        accountService.transfer(request.fromLogin(), request.toLogin(), request.amount());
        return ResponseEntity.ok().build();
    }

    private String extractLogin(Jwt jwt) {
        String login = jwt.getClaimAsString("preferred_username");
        return (login == null || login.isBlank()) ? jwt.getSubject() : login;
    }
}
