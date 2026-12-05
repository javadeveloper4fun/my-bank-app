package ru.yandex.practicum.cash.client;

import java.math.BigDecimal;
import java.util.Map;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;

/**
 * Клиент accounts-service для операций с балансом.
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
                .uri("http://accounts-service/api/accounts" + path)
                .bodyValue(Map.of("login", login, "amount", amount))
                .retrieve()
                .bodyToMono(BigDecimal.class)
                .block();
    }
}
