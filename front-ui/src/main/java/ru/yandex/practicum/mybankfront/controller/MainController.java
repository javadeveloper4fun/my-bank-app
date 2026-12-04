package ru.yandex.practicum.mybankfront.controller;

import java.time.LocalDate;
import java.util.List;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.annotation.RegisteredOAuth2AuthorizedClient;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import ru.yandex.practicum.mybankfront.controller.dto.AccountDto;
import ru.yandex.practicum.mybankfront.controller.dto.ProfileDto;
import ru.yandex.practicum.mybankfront.controller.dto.UpdateProfileRequest;
import ru.yandex.practicum.mybankfront.controller.dto.CashAction;

/**
 * Контроллер главной страницы банка с вызовами бэкенда через Gateway.
 */
@Controller
public class MainController {

    private final WebClient gateway;

    public MainController(WebClient.Builder builder) {
        this.gateway = builder.baseUrl("http://localhost:8090").build();
    }

    /**
     * Редирект с корня на страницу аккаунта.
     *
     * @return имя редиректа
     */
    @GetMapping
    public String index() {
        return "redirect:/account";
    }

    /**
     * Отображение главной страницы аккаунта с реальными данными из бэкенда.
     *
     * @param model   модель представления
     * @param client авторизованный клиент текущего пользователя
     * @return имя шаблона
     */
    @GetMapping("/account")
    public String getAccount(Model model,
            @RegisteredOAuth2AuthorizedClient("keycloak") OAuth2AuthorizedClient client) {
        String token = client.getAccessToken().getTokenValue();
        try {
            ProfileDto profile = gateway.get().uri("/api/accounts/me")
                    .header("Authorization", "Bearer " + token)
                    .retrieve()
                    .bodyToMono(ProfileDto.class)
                    .block();
            List<AccountDto> others = gateway.get().uri("/api/accounts/others")
                    .header("Authorization", "Bearer " + token)
                    .retrieve()
                    .bodyToFlux(AccountDto.class)
                    .collectList()
                    .block();
            fillModel(model, profile, others, null, null);
        } catch (WebClientResponseException ex) {
            fillModel(model, null, null, List.of(ex.getStatusText()), null);
        }
        return "main";
    }

    /**
     * Обновление данных профиля через бэкенд.
     *
     * @param model    модель представления
     * @param client   авторизованный клиент текущего пользователя
     * @param name     имя пользователя
     * @param birthdate дата рождения
     * @return имя шаблона
     */
    @PostMapping("/account")
    public String editAccount(
            Model model,
            @RegisteredOAuth2AuthorizedClient("keycloak") OAuth2AuthorizedClient client,
            @RequestParam("name") String name,
            @RequestParam("birthdate") LocalDate birthdate) {
        String token = client.getAccessToken().getTokenValue();
        try {
            UpdateProfileRequest request = new UpdateProfileRequest(name, birthdate);
            ProfileDto profile = gateway.put().uri("/api/accounts/me")
                    .header("Authorization", "Bearer " + token)
                    .bodyValue(request)
                    .retrieve()
                    .bodyToMono(ProfileDto.class)
                    .block();
            List<AccountDto> others = gateway.get().uri("/api/accounts/others")
                    .header("Authorization", "Bearer " + token)
                    .retrieve()
                    .bodyToFlux(AccountDto.class)
                    .collectList()
                    .block();
            fillModel(model, profile, others, null, "Профиль обновлён");
        } catch (WebClientResponseException ex) {
            String body = ex.getResponseBodyAsString();
            fillModel(model, null, null,
                    List.of(body != null && !body.isBlank() ? body : ex.getStatusText()), null);
        }
        return "main";
    }

    /**
     * Операции с наличными (заглушка Среза 1).
     *
     * @param model  модель представления
     * @param value  сумма
     * @param action действие
     * @return имя шаблона
     */
    @PostMapping("/cash")
    public String editCash(
            Model model,
            @RequestParam("value") int value,
            @RequestParam("action") CashAction action) {
        fillStubModel(model, null, "Операция выполнена (заглушка)");
        return "main";
    }

    /**
     * Перевод средств (заглушка Среза 1).
     *
     * @param model модель представления
     * @param value сумма
     * @param login логин получателя
     * @return имя шаблона
     */
    @PostMapping("/transfer")
    public String transfer(
            Model model,
            @RequestParam("value") int value,
            @RequestParam("login") String login) {
        fillStubModel(model, null, "Перевод выполнен (заглушка)");
        return "main";
    }

    private void fillModel(Model model, ProfileDto profile, List<AccountDto> others,
            List<String> errors, String info) {
        model.addAttribute("name", profile != null ? profile.name() : "");
        model.addAttribute("birthdate", profile != null ? profile.birthDate() : "");
        model.addAttribute("sum", profile != null ? profile.balance() : 0);
        model.addAttribute("accounts", others != null ? others : List.of());
        model.addAttribute("errors", errors);
        model.addAttribute("info", info);
    }

    private void fillStubModel(Model model, List<String> errors, String info) {
        model.addAttribute("name", "Иванов Иван");
        model.addAttribute("birthdate", "2000-01-01");
        model.addAttribute("sum", 0);
        model.addAttribute("accounts", List.of());
        model.addAttribute("errors", errors);
        model.addAttribute("info", info);
    }
}
