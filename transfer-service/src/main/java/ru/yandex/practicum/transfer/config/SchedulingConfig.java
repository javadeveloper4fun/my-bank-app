package ru.yandex.practicum.transfer.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Включает планировщик outbox.
 * Отключается свойством {@code app.outbox.scheduler.enabled=false}, например в тестах.
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "app.outbox.scheduler.enabled", havingValue = "true", matchIfMissing = true)
public class SchedulingConfig {
}
