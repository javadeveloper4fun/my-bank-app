package ru.yandex.practicum.accounts.exception;

/**
 * Исключение при недостатке средств на счете.
 */
public class InsufficientFundsException extends RuntimeException {

    /**
     * Создает исключение с сообщением.
     *
     * @param message сообщение об ошибке
     */
    public InsufficientFundsException(String message) {
        super(message);
    }
}
