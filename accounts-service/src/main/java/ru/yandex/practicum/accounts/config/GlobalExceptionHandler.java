package ru.yandex.practicum.accounts.config;

import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import ru.yandex.practicum.accounts.dto.ErrorDto;
import ru.yandex.practicum.accounts.exception.AccountNotFoundException;
import ru.yandex.practicum.accounts.exception.InsufficientFundsException;

/**
 * Обработка исключений REST-контроллеров.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * Ошибка валидации тела запроса.
     *
     * @param ex исключение валидации
     * @return ответ 400 с сообщением об ошибке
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
     * @param ex исключение с сообщением
     * @return ответ 400 с сообщением об ошибке
     */
    @ExceptionHandler({IllegalArgumentException.class, InsufficientFundsException.class})
    public ResponseEntity<ErrorDto> handleBadRequest(RuntimeException ex) {
        return ResponseEntity.badRequest().body(new ErrorDto(ex.getMessage()));
    }

    /**
     * Счет не найден.
     *
     * @param ex исключение с сообщением
     * @return ответ 404 с сообщением об ошибке
     */
    @ExceptionHandler(AccountNotFoundException.class)
    public ResponseEntity<ErrorDto> handleNotFound(AccountNotFoundException ex) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(new ErrorDto(ex.getMessage()));
    }
}
