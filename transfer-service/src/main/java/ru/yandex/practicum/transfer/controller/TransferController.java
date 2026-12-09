package ru.yandex.practicum.transfer.controller;

import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import ru.yandex.practicum.transfer.dto.TransferRequest;
import ru.yandex.practicum.transfer.service.TransferService;

/**
 * Контроллер переводов.
 */
@RestController
@RequestMapping("/api/transfers")
public class TransferController {

    private final TransferService transferService;

    /**
     * Создает контроллер переводов.
     *
     * @param transferService сервис переводов
     */
    public TransferController(TransferService transferService) {
        this.transferService = transferService;
    }

    /**
     * Выполняет перевод текущего пользователя.
     *
     * @param jwt     токен пользователя
     * @param request запрос перевода
     * @return пустой успешный ответ
     */
    @PostMapping
    @PreAuthorize("hasRole('USER') and hasRole('TRANSFER_WRITE')")
    public ResponseEntity<Void> transfer(@AuthenticationPrincipal Jwt jwt,
                                         @Valid @RequestBody TransferRequest request) {
        transferService.transfer(extractLogin(jwt), request.toLogin(), request.amount());
        return ResponseEntity.ok().build();
    }

    private String extractLogin(Jwt jwt) {
        String login = jwt.getClaimAsString("preferred_username");
        return (login == null || login.isBlank()) ? jwt.getSubject() : login;
    }
}
