package ru.yandex.practicum.accounts.config;

import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.reactive.function.client.WebClient;

/**
 * Конфигурация WebClient для межсервисных вызовов.
 */
@Configuration
public class WebClientConfig {

    /**
     * Создает builder WebClient с балансировкой нагрузки через Eureka.
     *
     * @return builder WebClient
     */
    @Bean
    @LoadBalanced
    public WebClient.Builder webClientBuilder() {
        return WebClient.builder();
    }
}
