package ru.yandex.practicum.accounts.repository;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.yandex.practicum.accounts.domain.Account;

/**
 * Репозиторий аккаунтов.
 */
public interface AccountRepository extends JpaRepository<Account, Long> {

    /**
     * Находит аккаунт по логину.
     *
     * @param login логин пользователя
     * @return найденный аккаунт
     */
    Optional<Account> findByLogin(String login);
}
