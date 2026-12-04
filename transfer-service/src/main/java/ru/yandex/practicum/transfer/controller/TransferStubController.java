package ru.yandex.practicum.transfer.controller;

import java.util.Map;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Контроллер-заглушка переводов для проверки изоляции прав в Срезе 1.
 */
@RestController
@RequestMapping("/api/transfers")
public class TransferStubController {

    /**
     * Выполняет перевод средств (заглушка).
     *
     * @param body тело запроса
     * @return статус операции
     */
    @PostMapping
    @PreAuthorize("hasRole('USER') and hasRole('TRANSFER_WRITE')")
    public Map<String, Object> transfer(@RequestBody Map<String, Object> body) {
        return Map.of("status", "OK");
    }
}
