package ru.yandex.practicum.accounts.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.yandex.practicum.accounts.domain.OutboxEvent;

/**
 * Репозиторий событий исходящих уведомлений (outbox).
 */
public interface OutboxRepository extends JpaRepository<OutboxEvent, Long> {

    /**
     * Возвращает неотправленные события в порядке возрастания идентификатора.
     *
     * @return список неотправленных событий
     */
    List<OutboxEvent> findBySentFalseOrderByIdAsc();
}
