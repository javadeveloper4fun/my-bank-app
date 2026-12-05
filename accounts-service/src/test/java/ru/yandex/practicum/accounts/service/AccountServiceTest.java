package ru.yandex.practicum.accounts.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.yandex.practicum.accounts.domain.Account;
import ru.yandex.practicum.accounts.domain.OutboxEvent;
import ru.yandex.practicum.accounts.dto.UpdateProfileRequest;
import ru.yandex.practicum.accounts.exception.AccountNotFoundException;
import ru.yandex.practicum.accounts.exception.InsufficientFundsException;
import ru.yandex.practicum.accounts.repository.AccountRepository;
import ru.yandex.practicum.accounts.repository.OutboxRepository;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Юнит-тесты сервиса аккаунтов.
 */
@ExtendWith(MockitoExtension.class)
class AccountServiceTest {

    @Mock
    private AccountRepository accountRepository;

    @Mock
    private OutboxRepository outboxRepository;

    @InjectMocks
    private AccountService accountService;

    /**
     * Проверяет обновление профиля с возрастом меньше 18 лет.
     */
    @Test
    void updateProfileUnderAgeThrowsException() {
        UpdateProfileRequest request = new UpdateProfileRequest("Иван", LocalDate.of(2010, 1, 1));
        assertThrows(IllegalArgumentException.class,
                () -> accountService.updateProfile("ivan", request));
        verify(outboxRepository, never()).save(any());
    }

    /**
     * Проверяет успешное обновление профиля с возрастом 18 лет и старше.
     */
    @Test
    void updateProfileValidAgeSavesProfileAndOutboxEvent() {
        Account account = new Account();
        account.setLogin("ivan");
        account.setBalance(BigDecimal.valueOf(1000));
        when(accountRepository.findByLogin("ivan")).thenReturn(Optional.of(account));
        when(accountRepository.save(any())).thenReturn(account);
        when(outboxRepository.save(any())).thenReturn(new OutboxEvent());

        UpdateProfileRequest request = new UpdateProfileRequest("Иванов Иван", LocalDate.of(2000, 1, 1));
        assertDoesNotThrow(() -> accountService.updateProfile("ivan", request));
        verify(outboxRepository).save(any(OutboxEvent.class));
    }

    /**
     * Проверяет успешное пополнение счета.
     */
    @Test
    void depositSuccessUpdatesBalance() {
        Account account = new Account();
        account.setLogin("ivan");
        account.setBalance(BigDecimal.valueOf(1000));
        when(accountRepository.findByLoginForUpdate("ivan")).thenReturn(Optional.of(account));
        when(accountRepository.save(any())).thenReturn(account);

        BigDecimal result = accountService.deposit("ivan", BigDecimal.valueOf(500));
        assertEquals(BigDecimal.valueOf(1500), result);
    }

    /**
     * Проверяет пополнение с неположительной суммой.
     */
    @Test
    void depositNegativeAmountThrowsException() {
        assertThrows(IllegalArgumentException.class,
                () -> accountService.deposit("ivan", BigDecimal.valueOf(-100)));
    }

    /**
     * Проверяет успешное снятие средств.
     */
    @Test
    void withdrawSuccessUpdatesBalance() {
        Account account = new Account();
        account.setLogin("ivan");
        account.setBalance(BigDecimal.valueOf(1000));
        when(accountRepository.findByLoginForUpdate("ivan")).thenReturn(Optional.of(account));
        when(accountRepository.save(any())).thenReturn(account);

        BigDecimal result = accountService.withdraw("ivan", BigDecimal.valueOf(300));
        assertEquals(BigDecimal.valueOf(700), result);
    }

    /**
     * Проверяет снятие суммы, превышающей баланс.
     */
    @Test
    void withdrawInsufficientFundsThrowsException() {
        Account account = new Account();
        account.setLogin("ivan");
        account.setBalance(BigDecimal.valueOf(100));
        when(accountRepository.findByLoginForUpdate("ivan")).thenReturn(Optional.of(account));

        assertThrows(InsufficientFundsException.class,
                () -> accountService.withdraw("ivan", BigDecimal.valueOf(500)));
    }

    /**
     * Проверяет успешный перевод между счетами.
     */
    @Test
    void transferSuccessUpdatesBothBalances() {
        Account from = new Account();
        from.setLogin("ivan");
        from.setBalance(BigDecimal.valueOf(1000));
        Account to = new Account();
        to.setLogin("petr");
        to.setBalance(BigDecimal.valueOf(500));
        when(accountRepository.findByLoginForUpdate("ivan")).thenReturn(Optional.of(from));
        when(accountRepository.findByLoginForUpdate("petr")).thenReturn(Optional.of(to));
        when(accountRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        assertDoesNotThrow(() -> accountService.transfer("ivan", "petr", BigDecimal.valueOf(300)));
        assertEquals(BigDecimal.valueOf(700), from.getBalance());
        assertEquals(BigDecimal.valueOf(800), to.getBalance());
    }

    /**
     * Проверяет перевод самому себе.
     */
    @Test
    void transferToSelfThrowsException() {
        assertThrows(IllegalArgumentException.class,
                () -> accountService.transfer("ivan", "ivan", BigDecimal.valueOf(100)));
    }

    /**
     * Проверяет перевод с недостаточными средствами.
     */
    @Test
    void transferInsufficientFundsThrowsException() {
        Account from = new Account();
        from.setLogin("ivan");
        from.setBalance(BigDecimal.valueOf(100));
        when(accountRepository.findByLoginForUpdate("ivan")).thenReturn(Optional.of(from));
        when(accountRepository.findByLoginForUpdate("petr")).thenReturn(Optional.of(new Account()));

        assertThrows(InsufficientFundsException.class,
                () -> accountService.transfer("ivan", "petr", BigDecimal.valueOf(500)));
    }

    /**
     * Проверяет перевод с несуществующим аккаунтом.
     */
    @Test
    void transferUnknownAccountThrowsException() {
        when(accountRepository.findByLoginForUpdate(anyString()))
                .thenReturn(Optional.empty());

        assertThrows(AccountNotFoundException.class,
                () -> accountService.transfer("ivan", "petr", BigDecimal.valueOf(100)));
    }
}
