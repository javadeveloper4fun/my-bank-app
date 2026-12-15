package ru.yandex.practicum.transfer.repository;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.yandex.practicum.transfer.domain.OutboxEvent;

/**
 * Репозиторий событий outbox.
 */
public interface OutboxRepository extends JpaRepository<OutboxEvent, Long> {

    /**
     * Возвращает неотправленные события по возрастанию идентификатора.
     *
     * @return список неотправленных событий
     */
    List<OutboxEvent> findBySentFalseOrderByIdAsc();
}
