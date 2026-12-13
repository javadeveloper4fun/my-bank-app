package ru.yandex.practicum.notifications.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Минимальная конфигурация безопасности для Notifications.
 * Взаимодействие с сервисом происходит только через Kafka,
 * REST-контроллеров нет, поэтому все запросы разрешены (в т.ч. Actuator).
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    /**
     * Создает цепочку фильтров безопасности без авторизации.
     * Actuator endpoints остаются доступными без токена.
     *
     * @param http конфигуратор безопасности
     * @return цепочка фильтров безопасности
     * @throws Exception при ошибке конфигурации
     */
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        return http
                .csrf(csrf -> csrf.disable())
                .authorizeHttpRequests(auth -> auth.anyRequest().permitAll())
                .build();
    }
}
