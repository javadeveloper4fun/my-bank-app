package ru.yandex.practicum.accounts.repository;

import java.util.Optional;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.yandex.practicum.accounts.domain.Account;

/**
 * Репозиторий аккаунтов.
 */
public interface AccountRepository extends JpaRepository<Account, Long> {

    /**
     * Находит аккаунт по логину с пессимистичной блокировкой строки для защиты от гонок.
     *
     * @param login логин пользователя
     * @return найденный аккаунт
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select a from Account a where a.login = :login")
    Optional<Account> findByLoginForUpdate(@Param("login") String login);

    /**
     * Находит аккаунт по логину.
     *
     * @param login логин пользователя
     * @return найденный аккаунт
     */
    Optional<Account> findByLogin(String login);
}
