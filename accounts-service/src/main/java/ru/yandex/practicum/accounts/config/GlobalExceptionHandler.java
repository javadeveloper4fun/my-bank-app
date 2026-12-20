package ru.yandex.practicum.accounts.config;

import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.resource.NoResourceFoundException;
import ru.yandex.practicum.accounts.dto.ErrorDto;
import ru.yandex.practicum.accounts.exception.AccountNotFoundException;
import ru.yandex.practicum.accounts.exception.InsufficientFundsException;

/**
 * Обработка исключений REST-контроллеров.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger LOG = LoggerFactory.getLogger(GlobalExceptionHandler.class);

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
        String result = message.isBlank() ? "Некорректный запрос" : message;
        LOG.warn("Ошибка валидации запроса: {}", result);
        return ResponseEntity.badRequest().body(new ErrorDto(result));
    }

    /**
     * Некорректный бизнес-запрос.
     *
     * @param ex исключение с сообщением
     * @return ответ 400 с сообщением об ошибке
     */
    @ExceptionHandler({IllegalArgumentException.class, InsufficientFundsException.class})
    public ResponseEntity<ErrorDto> handleBadRequest(RuntimeException ex) {
        LOG.warn("Отклонён запрос: {}", ex.getMessage());
        return ResponseEntity.badRequest().body(new ErrorDto(ex.getMessage()));
    }

    /**
     * Счёт не найден.
     *
     * @param ex исключение с сообщением
     * @return ответ 404 с сообщением об ошибке
     */
    @ExceptionHandler(AccountNotFoundException.class)
    public ResponseEntity<ErrorDto> handleNotFound(AccountNotFoundException ex) {
        LOG.warn("Счёт не найден: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(new ErrorDto(ex.getMessage()));
    }

    /**
     * Ошибка доступа.
     *
     * @param ex исключение доступа
     * @return ответ 403
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ErrorDto> handleAccessDenied(AccessDeniedException ex) {
        LOG.warn("Доступ запрещён: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(new ErrorDto("Доступ запрещён"));
    }

    /**
     * Ресурс не найден.
     *
     * @param ex исключение отсутствия ресурса
     * @return ответ 404
     */
    @ExceptionHandler(NoResourceFoundException.class)
    public ResponseEntity<ErrorDto> handleResourceNotFound(NoResourceFoundException ex) {
        LOG.warn("Ресурс не найден: {}", ex.getMessage());
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(new ErrorDto("Ресурс не найден"));
    }

    /**
     * Непредвиденная ошибка сервера.
     *
     * @param ex исключение
     * @return ответ 500 с безопасным сообщением
     */
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ErrorDto> handleUnexpected(Exception ex) {
        LOG.error("Внутренняя ошибка сервера", ex);
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(new ErrorDto("Внутренняя ошибка сервера"));
    }
}
