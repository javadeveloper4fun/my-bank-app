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
import ru.yandex.practicum.accounts.repository.AccountRepository;

/**
 * Сервис для работы с профилями и счетами пользователей.
 */
@Service
public class AccountService {

    private static final int MIN_AGE = 18;

    private final AccountRepository accountRepository;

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
        Account account = accountRepository.findByLogin(login)
                .orElseThrow(() -> new AccountNotFoundException("Аккаунт не найден: " + login));
        return toDto(account);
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
        Account account = accountRepository.findByLogin(login)
                .orElseThrow(() -> new AccountNotFoundException("Аккаунт не найден: " + login));
        account.setName(request.name());
        account.setBirthDate(request.birthDate());
        return toDto(accountRepository.save(account));
    }

    /**
     * Возвращает список остальных пользователей (без баланса) для перевода.
     *
     * @param excludeLogin логин текущего пользователя, которого нужно исключить
     * @return список DTO остальных аккаунтов
     */
    public List<OthersAccountDto> getOthers(String excludeLogin) {
        return accountRepository.findAll().stream()
                .filter(account -> !account.getLogin().equals(excludeLogin))
                .map(account -> new OthersAccountDto(account.getLogin(), account.getName()))
                .collect(Collectors.toList());
    }

    /**
     * Внутреннее пополнение счёта (для межсервисных вызовов).
     *
     * @param login  логин пользователя
     * @param amount сумма пополнения
     * @return обновлённый баланс
     * @throws AccountNotFoundException если аккаунт не найден
     */
    @Transactional
    public BigDecimal deposit(String login, BigDecimal amount) {
        Account account = accountRepository.findByLogin(login)
                .orElseThrow(() -> new AccountNotFoundException("Аккаунт не найден: " + login));
        account.setBalance(account.getBalance().add(amount));
        return accountRepository.save(account).getBalance();
    }

    private AccountDto toDto(Account account) {
        return new AccountDto(
                account.getLogin(),
                account.getName(),
                account.getBirthDate(),
                account.getBalance());
    }
}
