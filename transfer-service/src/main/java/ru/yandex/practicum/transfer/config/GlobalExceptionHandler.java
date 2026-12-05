package ru.yandex.practicum.transfer.config;

import java.util.stream.Collectors;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import ru.yandex.practicum.transfer.dto.ErrorDto;

/**
 * Обработка ошибок transfer-service.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * Пробрасывает ошибки downstream-сервисов.
     *
     * @param ex ошибка WebClient
     * @return исходный статус и тело
     */
    @ExceptionHandler(WebClientResponseException.class)
    public ResponseEntity<String> handleWebClient(WebClientResponseException ex) {
        String body = ex.getResponseBodyAsString();
        return ResponseEntity.status(ex.getStatusCode())
                .contentType(MediaType.APPLICATION_JSON)
                .body(body == null || body.isBlank() ? "{\"message\":\"Ошибка сервиса счетов\"}" : body);
    }

    /**
     * Ошибка валидации.
     *
     * @param ex исключение
     * @return ответ 400
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorDto> handleValidation(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .collect(Collectors.joining("; "));
        return ResponseEntity.badRequest().body(new ErrorDto(message.isBlank() ? "Некорректный запрос" : message));
    }

    /**
     * Некорректный бизнес-запрос.
     *
     * @param ex исключение
     * @return ответ 400
     */
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ErrorDto> handleBadRequest(IllegalArgumentException ex) {
        return ResponseEntity.badRequest().body(new ErrorDto(ex.getMessage()));
    }

    /**
     * Ошибка недоступности зависимостей.
     *
     * @param ex исключение
     * @return ответ 503
     */
    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<ErrorDto> handleUnavailable(IllegalStateException ex) {
        return ResponseEntity.status(503).body(new ErrorDto(ex.getMessage()));
    }
}
