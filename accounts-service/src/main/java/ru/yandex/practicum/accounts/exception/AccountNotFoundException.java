package ru.yandex.practicum.accounts.exception;

/**
 * Исключение, выбрасываемое, когда аккаунт не найден.
 */
public class AccountNotFoundException extends RuntimeException {

    public AccountNotFoundException(String message) {
        super(message);
    }
}
