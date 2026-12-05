package ru.yandex.practicum.accounts.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.yandex.practicum.accounts.domain.Account;
import ru.yandex.practicum.accounts.dto.AccountDto;
import ru.yandex.practicum.accounts.dto.OthersAccountDto;
import ru.yandex.practicum.accounts.dto.UpdateProfileRequest;
import ru.yandex.practicum.accounts.exception.AccountNotFoundException;
import ru.yandex.practicum.accounts.exception.InsufficientFundsException;
import ru.yandex.practicum.accounts.repository.AccountRepository;

/**
 * Сервис для работы с профилями и счетами пользователей.
 */
@Service
public class AccountService {

    private static final int MIN_AGE = 18;

    private final AccountRepository accountRepository;

    /**
     * Создает сервис аккаунтов.
     *
     * @param accountRepository репозиторий аккаунтов
     */
    public AccountService(AccountRepository accountRepository) {
        this.accountRepository = accountRepository;
    }

    /**
     * Возвращает профиль пользователя по логину.
     *
     * @param login логин пользователя
     * @return DTO профиля
     * @throws AccountNotFoundException если аккаунт не найден
     */
    public AccountDto getProfile(String login) {
        return toDto(getAccount(login));
    }

    /**
     * Обновляет профиль пользователя с проверкой возраста (18+).
     *
     * @param login   логин пользователя
     * @param request новые данные профиля
     * @return обновлённый DTO профиля
     * @throws AccountNotFoundException если аккаунт не найден
     * @throws IllegalArgumentException если возраст менее 18 лет
     */
    @Transactional
    public AccountDto updateProfile(String login, UpdateProfileRequest request) {
        if (request.birthDate().isAfter(LocalDate.now().minusYears(MIN_AGE))) {
            throw new IllegalArgumentException("Возраст должен быть не менее 18 лет");
        }
        Account account = getAccount(login);
        account.setName(request.name());
        account.setBirthDate(request.birthDate());
        return toDto(accountRepository.save(account));
    }

    /**
     * Возвращает список остальных пользователей для переводов.
     *
     * @param excludeLogin логин текущего пользователя
     * @return список DTO получателей
     */
    public List<OthersAccountDto> getOthers(String excludeLogin) {
        return accountRepository.findAll().stream()
                .filter(account -> !account.getLogin().equals(excludeLogin))
                .map(account -> new OthersAccountDto(account.getLogin(), account.getName()))
                .collect(Collectors.toList());
    }

    /**
     * Внутреннее пополнение счета.
     *
     * @param login  логин пользователя
     * @param amount сумма пополнения
     * @return обновлённый баланс
     * @throws AccountNotFoundException если аккаунт не найден
     * @throws IllegalArgumentException если сумма не положительная
     */
    @Transactional
    public BigDecimal deposit(String login, BigDecimal amount) {
        validateAmount(amount);
        Account account = getAccount(login);
        account.setBalance(account.getBalance().add(amount));
        return accountRepository.save(account).getBalance();
    }

    /**
     * Внутреннее снятие средств со счета.
     *
     * @param login  логин пользователя
     * @param amount сумма снятия
     * @return обновлённый баланс
     * @throws AccountNotFoundException    если аккаунт не найден
     * @throws IllegalArgumentException    если сумма не положительная
     * @throws InsufficientFundsException  если средств недостаточно
     */
    @Transactional
    public BigDecimal withdraw(String login, BigDecimal amount) {
        validateAmount(amount);
        Account account = getAccount(login);
        ensureSufficientFunds(account, amount);
        account.setBalance(account.getBalance().subtract(amount));
        return accountRepository.save(account).getBalance();
    }

    /**
     * Внутренний перевод между счетами.
     *
     * @param fromLogin логин отправителя
     * @param toLogin   логин получателя
     * @param amount    сумма перевода
     * @throws AccountNotFoundException    если аккаунт не найден
     * @throws IllegalArgumentException    если сумма не положительная или перевод самому себе
     * @throws InsufficientFundsException  если средств недостаточно
     */
    @Transactional
    public void transfer(String fromLogin, String toLogin, BigDecimal amount) {
        validateAmount(amount);
        if (fromLogin.equals(toLogin)) {
            throw new IllegalArgumentException("Нельзя переводить средства самому себе");
        }
        Account from = getAccount(fromLogin);
        Account to = getAccount(toLogin);
        ensureSufficientFunds(from, amount);
        from.setBalance(from.getBalance().subtract(amount));
        to.setBalance(to.getBalance().add(amount));
        accountRepository.save(from);
        accountRepository.save(to);
    }

    private Account getAccount(String login) {
        return accountRepository.findByLogin(login)
                .orElseThrow(() -> new AccountNotFoundException("Счет не найден: " + login));
    }

    private void validateAmount(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            throw new IllegalArgumentException("Сумма должна быть больше нуля");
        }
    }

    private void ensureSufficientFunds(Account account, BigDecimal amount) {
        if (account.getBalance().compareTo(amount) < 0) {
            throw new InsufficientFundsException("Недостаточно средств на счете");
        }
    }

    private AccountDto toDto(Account account) {
        return new AccountDto(
                account.getLogin(),
                account.getName(),
                account.getBirthDate(),
                account.getBalance());
    }
}
