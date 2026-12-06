package ru.yandex.practicum.cash.client;

import java.math.BigDecimal;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

/**
 * Клиент accounts-service для операций с балансом.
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
     * Пополняет баланс.
     *
     * @param login  логин пользователя
     * @param amount сумма
     * @return новый баланс
     */
    public BigDecimal deposit(String login, BigDecimal amount) {
        return post("/internal/deposit", login, amount);
    }

    /**
     * Снимает средства.
     *
     * @param login  логин пользователя
     * @param amount сумма
     * @return новый баланс
     */
    public BigDecimal withdraw(String login, BigDecimal amount) {
        return post("/internal/withdraw", login, amount);
    }

    private BigDecimal post(String path, String login, BigDecimal amount) {
        return webClient.post()
                .uri(baseUrl + "/api/accounts" + path)
                .bodyValue(Map.of("login", login, "amount", amount))
                .retrieve()
                .bodyToMono(BigDecimal.class)
                .block();
    }
}
