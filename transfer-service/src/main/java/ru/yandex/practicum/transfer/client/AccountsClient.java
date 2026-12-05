package ru.yandex.practicum.transfer.client;

import java.math.BigDecimal;
import java.util.Map;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

/**
 * Клиент accounts-service для переводов.
 */
@Component
public class AccountsClient {

    private final WebClient webClient;

    /**
     * Создает клиента accounts-service.
     *
     * @param builder builder WebClient
     */
    public AccountsClient(WebClient.Builder builder) {
        this.webClient = builder.build();
    }

    /**
     * Выполняет перевод.
     *
     * @param fromLogin логин отправителя
     * @param toLogin   логин получателя
     * @param amount    сумма
     */
    public void transfer(String fromLogin, String toLogin, BigDecimal amount) {
        webClient.post()
                .uri("http://accounts-service/api/accounts/internal/transfer")
                .bodyValue(Map.of("fromLogin", fromLogin, "toLogin", toLogin, "amount", amount))
                .retrieve()
                .toBodilessEntity()
                .block();
    }
}
