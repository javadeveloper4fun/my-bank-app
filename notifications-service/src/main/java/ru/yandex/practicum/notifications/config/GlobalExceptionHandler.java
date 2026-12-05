package ru.yandex.practicum.notifications.config;

import java.util.stream.Collectors;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import ru.yandex.practicum.notifications.dto.ErrorDto;

/**
 * Обработка ошибок API уведомлений.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    /**
     * Ошибка валидации запроса.
     *
     * @param ex исключение валидации
     * @return ответ 400
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ErrorDto> handleValidation(MethodArgumentNotValidException ex) {
        String message = ex.getBindingResult().getFieldErrors().stream()
                .map(FieldError::getDefaultMessage)
                .collect(Collectors.joining("; "));
        return ResponseEntity.badRequest().body(new ErrorDto(message.isBlank() ? "Некорректный запрос" : message));
    }
}
