package ru.yandex.practicum.mybankfront.controller;

import jakarta.servlet.http.HttpServletRequest;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.annotation.RegisteredOAuth2AuthorizedClient;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizedClientRepository;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.reactive.function.client.WebClient;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import ru.yandex.practicum.mybankfront.controller.dto.AccountDto;
import ru.yandex.practicum.mybankfront.controller.dto.CashAction;
import ru.yandex.practicum.mybankfront.controller.dto.CashRequest;
import ru.yandex.practicum.mybankfront.controller.dto.ProfileDto;
import ru.yandex.practicum.mybankfront.controller.dto.TransferRequest;
import ru.yandex.practicum.mybankfront.controller.dto.UpdateProfileRequest;

/**
 * Контроллер главной страницы банка и вспомогательных сервисов через Gateway.
 */
@Controller
public class MainController {

    private static final Logger LOG = LoggerFactory.getLogger(MainController.class);

    private final WebClient gateway;
    private final OAuth2AuthorizedClientRepository authorizedClientRepository;

    /**
     * Создаёт контроллер главной страницы.
     *
     * @param builder                    builder WebClient
     * @param gatewayUrl                 базовый URL gateway
     * @param authorizedClientRepository репозиторий авторизованных клиентов OAuth2
     */
    public MainController(WebClient.Builder builder,
                          @Value("${gateway.url:http://localhost:8090}") String gatewayUrl,
                          OAuth2AuthorizedClientRepository authorizedClientRepository) {
        this.gateway = builder.baseUrl(gatewayUrl).build();
        this.authorizedClientRepository = authorizedClientRepository;
    }

    /**
     * Перенаправляет на страницу аккаунта.
     *
     * @return URL редиректа
     */
    @GetMapping
    public String index() {
        return "redirect:/account";
    }

    /**
     * Отображает главную страницу банка с данными из accounts-service.
     * Если пользователь не авторизован, показывает пустую страницу с кнопкой "Войти".
     *
     * @param model   модель представления
     * @param request HTTP-запрос (требуется для загрузки авторизованного клиента OAuth2)
     * @return имя шаблона
     */
    @GetMapping("/account")
    public String getAccount(Model model, HttpServletRequest request) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();

        if (authentication == null || !authentication.isAuthenticated()
                || "anonymousUser".equals(authentication.getName())) {
            fillModel(model, null, null, null, null, null);
            return "main";
        }

        OAuth2AuthorizedClient client = authorizedClientRepository.loadAuthorizedClient(
                "keycloak", authentication, request);

        if (client == null) {
            fillModel(model, null, null, null, null, null);
            return "main";
        }

        String token = client.getAccessToken().getTokenValue();
        String username = client.getPrincipalName();
        try {
            LOG.debug("Запрос данных аккаунта через Gateway: username={}", username);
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
            fillModel(model, profile, others, null, null, username);
        } catch (WebClientResponseException ex) {
            LOG.warn("Ошибка ответа Gateway при загрузке аккаунта: username={}, status={}",
                    username, ex.getStatusCode());
            fillModel(model, null, null, List.of(extractMessage(ex)), null, username);
        } catch (Exception ex) {
            LOG.error("Ошибка при загрузке аккаунта через Gateway: username={}", username, ex);
            fillModel(model, null, null, List.of("Сервис счётов временно недоступен"), null, username);
        }
        return "main";
    }

    /**
     * Обновляет данные профиля через accounts-service.
     *
     * @param model     модель представления
     * @param client    авторизованный OAuth2 клиент
     * @param name      имя пользователя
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
        String username = client.getPrincipalName();
        try {
            LOG.debug("Запрос обновления профиля через Gateway: username={}", username);
            UpdateProfileRequest request = new UpdateProfileRequest(name, birthdate);
            ProfileDto profile = gateway.put().uri("/api/accounts/me")
                    .header("Authorization", "Bearer " + token)
                    .bodyValue(request)
                    .retrieve()
                    .bodyToMono(ProfileDto.class)
                    .block();
            List<AccountDto> others = loadOthers(token);
            LOG.info("Профиль обновлён через Gateway: username={}", username);
            fillModel(model, profile, others, null, "Профиль обновлён", username);
        } catch (WebClientResponseException ex) {
            LOG.warn("Ошибка ответа Gateway при обновлении профиля: username={}, status={}",
                    username, ex.getStatusCode());
            fillModel(model, loadProfile(token), loadOthers(token), List.of(extractMessage(ex)), null, username);
        } catch (Exception ex) {
            LOG.error("Ошибка при обновлении профиля через Gateway: username={}", username, ex);
            fillModel(model, null, null, List.of("Сервис счётов временно недоступен"), null, username);
        }
        return "main";
    }

    /**
     * Выполняет операцию с наличными через cash-service.
     *
     * @param model  модель представления
     * @param client авторизованный OAuth2 клиент
     * @param value  сумма
     * @param action действие
     * @return имя шаблона
     */
    @PostMapping("/cash")
    public String editCash(
            Model model,
            @RegisteredOAuth2AuthorizedClient("keycloak") OAuth2AuthorizedClient client,
            @RequestParam("value") BigDecimal value,
            @RequestParam("action") CashAction action) {
        String token = client.getAccessToken().getTokenValue();
        String username = client.getPrincipalName();
        try {
            LOG.debug("Запрос операции с наличными через Gateway: username={}, action={}, amount={}",
                    username, action, value);
            gateway.post().uri("/api/cash")
                    .header("Authorization", "Bearer " + token)
                    .bodyValue(new CashRequest(action.name(), value))
                    .retrieve()
                    .toBodilessEntity()
                    .block();
            LOG.info("Операция с наличными выполнена через Gateway: username={}, action={}, amount={}",
                    username, action, value);
            fillModel(model, loadProfile(token), loadOthers(token), null, "Операция выполнена", username);
        } catch (WebClientResponseException ex) {
            LOG.warn("Ошибка ответа Gateway при операции с наличными: username={}, action={}, status={}",
                    username, action, ex.getStatusCode());
            fillModel(model, loadProfile(token), loadOthers(token), List.of(extractMessage(ex)), null, username);
        } catch (Exception ex) {
            LOG.error("Ошибка при операции с наличными через Gateway: username={}, action={}",
                    username, action, ex);
            fillModel(model, loadProfile(token), loadOthers(token),
                    List.of("Сервис наличных операций временно недоступен"), null, username);
        }
        return "main";
    }

    /**
     * Выполняет перевод через transfer-service.
     *
     * @param model  модель представления
     * @param client авторизованный OAuth2 клиент
     * @param value  сумма
     * @param login  логин получателя
     * @return имя шаблона
     */
    @PostMapping("/transfer")
    public String transfer(
            Model model,
            @RegisteredOAuth2AuthorizedClient("keycloak") OAuth2AuthorizedClient client,
            @RequestParam("value") BigDecimal value,
            @RequestParam("login") String login) {
        String token = client.getAccessToken().getTokenValue();
        String username = client.getPrincipalName();
        try {
            LOG.debug("Запрос перевода через Gateway: username={}, toLogin={}, amount={}",
                    username, login, value);
            gateway.post().uri("/api/transfers")
                    .header("Authorization", "Bearer " + token)
                    .bodyValue(new TransferRequest(login, value))
                    .retrieve()
                    .toBodilessEntity()
                    .block();
            LOG.info("Перевод выполнен через Gateway: username={}, toLogin={}, amount={}",
                    username, login, value);
            fillModel(model, loadProfile(token), loadOthers(token), null, "Перевод выполнен", username);
        } catch (WebClientResponseException ex) {
            LOG.warn("Ошибка ответа Gateway при переводе: username={}, toLogin={}, status={}",
                    username, login, ex.getStatusCode());
            fillModel(model, loadProfile(token), loadOthers(token), List.of(extractMessage(ex)), null, username);
        } catch (Exception ex) {
            LOG.error("Ошибка при переводе через Gateway: username={}, toLogin={}", username, login, ex);
            fillModel(model, loadProfile(token), loadOthers(token),
                    List.of("Сервис переводов временно недоступен"), null, username);
        }
        return "main";
    }

    private ProfileDto loadProfile(String token) {
        try {
            return gateway.get().uri("/api/accounts/me")
                    .header("Authorization", "Bearer " + token)
                    .retrieve()
                    .bodyToMono(ProfileDto.class)
                    .block();
        } catch (Exception ex) {
            return null;
        }
    }

    private List<AccountDto> loadOthers(String token) {
        try {
            return gateway.get().uri("/api/accounts/others")
                    .header("Authorization", "Bearer " + token)
                    .retrieve()
                    .bodyToFlux(AccountDto.class)
                    .collectList()
                    .block();
        } catch (Exception ex) {
            return List.of();
        }
    }

    private void fillModel(Model model, ProfileDto profile, List<AccountDto> others,
            List<String> errors, String info, String username) {
        model.addAttribute("name", profile != null ? profile.name() : "");
        model.addAttribute("birthdate", profile != null ? profile.birthDate() : "");
        model.addAttribute("sum", profile != null ? profile.balance() : 0);
        model.addAttribute("accounts", others != null ? others : List.of());
        model.addAttribute("errors", errors);
        model.addAttribute("info", info);
        model.addAttribute("username", username);
    }

    private String extractMessage(WebClientResponseException ex) {
        String body = ex.getResponseBodyAsString();
        if (body != null && body.contains("\"message\"")) {
            int start = body.indexOf("\"message\"");
            int colon = body.indexOf(':', start);
            int firstQuote = body.indexOf('"', colon + 1);
            int lastQuote = body.indexOf('"', firstQuote + 1);
            if (firstQuote >= 0 && lastQuote > firstQuote) {
                return body.substring(firstQuote + 1, lastQuote);
            }
        }
        return body == null || body.isBlank() ? ex.getStatusText() : body;
    }
}
