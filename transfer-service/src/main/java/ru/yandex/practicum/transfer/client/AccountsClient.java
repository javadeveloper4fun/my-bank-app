package ru.yandex.practicum.transfer.client;

import java.math.BigDecimal;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

/**
 * Клиент accounts-service для переводов.
 */
@Component
public class AccountsClient {

    private final WebClient webClient;
    private final String baseUrl;

    /**
     * Создает клиента accounts-service.
     *
     * @param builder builder WebClient
     * @param baseUrl базовый URL accounts-service
     */
    public AccountsClient(WebClient.Builder builder,
                  @Value("${clients.accounts.url:http://accounts-service}") String baseUrl) {
        this.webClient = builder.build();
        this.baseUrl = baseUrl;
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
                .uri(baseUrl + "/api/accounts/internal/transfer")
                .bodyValue(Map.of("fromLogin", fromLogin, "toLogin", toLogin, "amount", amount))
                .retrieve()
                .toBodilessEntity()
                .block();
    }
}
