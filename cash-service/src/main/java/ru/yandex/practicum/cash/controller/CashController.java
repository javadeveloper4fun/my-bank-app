package ru.yandex.practicum.cash.controller;

import jakarta.validation.Valid;
import java.math.BigDecimal;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.yandex.practicum.cash.dto.AmountRequest;
import ru.yandex.practicum.cash.dto.CashRequest;
import ru.yandex.practicum.cash.dto.CashResponse;
import ru.yandex.practicum.cash.model.CashAction;
import ru.yandex.practicum.cash.service.CashService;

/**
 * Контроллер операций с наличными.
 */
@RestController
@RequestMapping("/api/cash")
public class CashController {

    private final CashService cashService;

    /**
     * Создает контроллер наличных операций.
     *
     * @param cashService сервис наличных операций
     */
    public CashController(CashService cashService) {
        this.cashService = cashService;
    }

    /**
     * Выполняет операцию наличных из UI.
     *
     * @param jwt     токен пользователя
     * @param request запрос операции
     * @return новый баланс
     */
    @PostMapping
    @PreAuthorize("hasRole('USER') and hasRole('CASH_WRITE')")
    public ResponseEntity<CashResponse> cash(@AuthenticationPrincipal Jwt jwt,
                                             @Valid @RequestBody CashRequest request) {
        BigDecimal balance = request.action() == CashAction.PUT
                ? cashService.deposit(extractLogin(jwt), request.amount())
                : cashService.withdraw(extractLogin(jwt), request.amount());
        return ResponseEntity.ok(new CashResponse(balance));
    }

    /**
     * Пополняет счет.
     *
     * @param jwt     токен пользователя
     * @param request запрос суммы
     * @return новый баланс
     */
    @PostMapping("/deposit")
    @PreAuthorize("hasRole('USER') and hasRole('CASH_WRITE')")
    public ResponseEntity<CashResponse> deposit(@AuthenticationPrincipal Jwt jwt,
                                                @Valid @RequestBody AmountRequest request) {
        return ResponseEntity.ok(new CashResponse(cashService.deposit(extractLogin(jwt), request.amount())));
    }

    /**
     * Снимает средства.
     *
     * @param jwt     токен пользователя
     * @param request запрос суммы
     * @return новый баланс
     */
    @PostMapping("/withdraw")
    @PreAuthorize("hasRole('USER') and hasRole('CASH_WRITE')")
    public ResponseEntity<CashResponse> withdraw(@AuthenticationPrincipal Jwt jwt,
                                                 @Valid @RequestBody AmountRequest request) {
        return ResponseEntity.ok(new CashResponse(cashService.withdraw(extractLogin(jwt), request.amount())));
    }

    private String extractLogin(Jwt jwt) {
        String login = jwt.getClaimAsString("preferred_username");
        return (login == null || login.isBlank()) ? jwt.getSubject() : login;
    }
}
