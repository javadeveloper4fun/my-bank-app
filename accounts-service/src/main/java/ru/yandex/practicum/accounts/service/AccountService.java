package ru.yandex.practicum.accounts.service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.yandex.practicum.accounts.domain.Account;
import ru.yandex.practicum.accounts.domain.OutboxEvent;
import ru.yandex.practicum.accounts.dto.AccountDto;
import ru.yandex.practicum.accounts.dto.OthersAccountDto;
import ru.yandex.practicum.accounts.dto.UpdateProfileRequest;
import ru.yandex.practicum.accounts.exception.AccountNotFoundException;
import ru.yandex.practicum.accounts.exception.InsufficientFundsException;
import ru.yandex.practicum.accounts.repository.AccountRepository;
import ru.yandex.practicum.accounts.repository.OutboxRepository;

/**
 * Сервис для работы с профилями и счетами пользователей.
 */
@Service
public class AccountService {

    private static final int MIN_AGE = 18;
    private static final Logger LOG = LoggerFactory.getLogger(AccountService.class);

    private final AccountRepository accountRepository;
    private final OutboxRepository outboxRepository;

    /**
     * Создаёт сервис аккаунтов.
     *
     * @param accountRepository репозиторий аккаунтов
     * @param outboxRepository  репозиторий событий outbox
     */
    public AccountService(AccountRepository accountRepository,
                          OutboxRepository outboxRepository) {
        this.accountRepository = accountRepository;
        this.outboxRepository = outboxRepository;
    }

    /**
     * Возвращает профиль пользователя по логину.
     *
     * @param login логин пользователя
     * @return DTO профиля
     * @throws AccountNotFoundException если аккаунт не найден
     */
    public AccountDto getProfile(String login) {
        LOG.debug("Запрос профиля: login={}", login);
        return toDto(getAccount(login));
    }

    /**
     * Обновляет профиль пользователя и проверяет возраст (18+).
     * Событие {@code PROFILE_UPDATE} сохраняется в outbox в той же транзакции.
     *
     * @param login   логин пользователя
     * @param request новые данные профиля
     * @return обновлённый DTO профиля
     * @throws AccountNotFoundException если аккаунт не найден
     * @throws IllegalArgumentException если возраст менее 18 лет
     */
    @Transactional
    public AccountDto updateProfile(String login, UpdateProfileRequest request) {
        LOG.debug("Запрос обновления профиля: login={}", login);
        if (request.birthDate().isAfter(LocalDate.now().minusYears(MIN_AGE))) {
            LOG.warn("Отклонено обновление профиля: login={}, причина=возраст меньше 18 лет", login);
            throw new IllegalArgumentException("Возраст должен быть не менее 18 лет");
        }
        Account account = getAccount(login);
        account.setName(request.name());
        account.setBirthDate(request.birthDate());
        accountRepository.save(account);

        saveOutboxEvent(login, "PROFILE_UPDATE", "Профиль обновлён для пользователя " + login,
                LocalDateTime.now());

        LOG.info("Профиль обновлён: login={}", login);
        return toDto(account);
    }

    /**
     * Возвращает список остальных пользователей для переводов.
     *
     * @param excludeLogin логин текущего пользователя
     * @return список DTO пользователей
     */
    public List<OthersAccountDto> getOthers(String excludeLogin) {
        LOG.debug("Запрос списка получателей: excludeLogin={}", excludeLogin);
        return accountRepository.findAll().stream()
                .filter(account -> !account.getLogin().equals(excludeLogin))
                .map(account -> new OthersAccountDto(account.getLogin(), account.getName()))
                .collect(Collectors.toList());
    }

    /**
     * Выполняет пополнение счёта с блокировкой строки баланса.
     * Событие {@code DEPOSIT} сохраняется в outbox в той же транзакции.
     *
     * @param login  логин пользователя
     * @param amount сумма пополнения
     * @return обновлённый баланс
     * @throws AccountNotFoundException если аккаунт не найден
     * @throws IllegalArgumentException если сумма не положительная
     */
    @Transactional
    public BigDecimal deposit(String login, BigDecimal amount) {
        LOG.debug("Запрос пополнения: login={}, amount={}", login, amount);
        validateAmount(amount);
        Account account = getAccountForUpdate(login);
        account.setBalance(account.getBalance().add(amount));
        BigDecimal updatedBalance = accountRepository.save(account).getBalance();

        saveOutboxEvent(login, "DEPOSIT", "Пополнение на сумму " + amount, LocalDateTime.now());
        LOG.info("Пополнение выполнено: login={}, amount={}, updatedBalance={}", login, amount, updatedBalance);
        return updatedBalance;
    }

    /**
     * Выполняет снятие средств со счёта с блокировкой строки баланса.
     * Событие {@code WITHDRAW} сохраняется в outbox в той же транзакции.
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
        LOG.debug("Запрос снятия: login={}, amount={}", login, amount);
        validateAmount(amount);
        Account account = getAccountForUpdate(login);
        ensureSufficientFunds(account, amount);
        account.setBalance(account.getBalance().subtract(amount));
        BigDecimal updatedBalance = accountRepository.save(account).getBalance();

        saveOutboxEvent(login, "WITHDRAW", "Снятие на сумму " + amount, LocalDateTime.now());
        LOG.info("Снятие выполнено: login={}, amount={}, updatedBalance={}", login, amount, updatedBalance);
        return updatedBalance;
    }

    /**
     * Выполняет перевод средств между счетами с блокировкой обоих аккаунтов.
     * Оба аккаунта блокируются в лексикографическом порядке логинов для предотвращения deadlock.
     * Два события {@code TRANSFER} сохраняются в outbox в той же транзакции.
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
        LOG.debug("Запрос перевода: fromLogin={}, toLogin={}, amount={}", fromLogin, toLogin, amount);
        validateAmount(amount);
        if (fromLogin.equals(toLogin)) {
            LOG.warn("Отклонён перевод самому себе: fromLogin={}, toLogin={}, amount={}",
                    fromLogin, toLogin, amount);
            throw new IllegalArgumentException("Нельзя переводить средства самому себе");
        }

        String first;
        String second;
        if (fromLogin.compareTo(toLogin) < 0) {
            first = fromLogin;
            second = toLogin;
        } else {
            first = toLogin;
            second = fromLogin;
        }

        Account firstAccount = getAccountForUpdate(first);
        Account secondAccount = getAccountForUpdate(second);

        Account from = firstAccount.getLogin().equals(fromLogin) ? firstAccount : secondAccount;
        Account to = firstAccount.getLogin().equals(toLogin) ? firstAccount : secondAccount;

        ensureSufficientFunds(from, amount);
        from.setBalance(from.getBalance().subtract(amount));
        to.setBalance(to.getBalance().add(amount));
        accountRepository.save(from);
        accountRepository.save(to);

        LocalDateTime now = LocalDateTime.now();
        saveOutboxEvent(fromLogin, "TRANSFER", "Перевод " + amount + " пользователю " + toLogin, now);
        saveOutboxEvent(toLogin, "TRANSFER", "Получен перевод " + amount + " от " + fromLogin, now);
        LOG.info("Перевод выполнен: fromLogin={}, toLogin={}, amount={}", fromLogin, toLogin, amount);
    }

    private void saveOutboxEvent(String login, String eventType, String message, LocalDateTime createdAt) {
        OutboxEvent event = new OutboxEvent();
        event.setEventId(UUID.randomUUID().toString());
        event.setLogin(login);
        event.setEventType(eventType);
        event.setMessage(message);
        event.setSent(false);
        event.setCreatedAt(createdAt);
        outboxRepository.save(event);
    }

    private Account getAccount(String login) {
        return accountRepository.findByLogin(login)
                .orElseThrow(() -> new AccountNotFoundException("Счёт не найден: " + login));
    }

    private Account getAccountForUpdate(String login) {
        return accountRepository.findByLoginForUpdate(login)
                .orElseThrow(() -> new AccountNotFoundException("Счёт не найден: " + login));
    }

    private void validateAmount(BigDecimal amount) {
        if (amount == null || amount.signum() <= 0) {
            LOG.warn("Отклонена операция: некорректная сумма amount={}", amount);
            throw new IllegalArgumentException("Сумма должна быть больше нуля");
        }
    }

    private void ensureSufficientFunds(Account account, BigDecimal amount) {
        if (account.getBalance().compareTo(amount) < 0) {
            LOG.warn("Отклонена операция: недостаточно средств login={}, amount={}", account.getLogin(), amount);
            throw new InsufficientFundsException("Недостаточно средств на счёте");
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
