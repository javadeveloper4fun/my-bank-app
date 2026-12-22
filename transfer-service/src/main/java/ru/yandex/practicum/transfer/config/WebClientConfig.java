package ru.yandex.practicum.transfer.config;

import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.boot.web.reactive.function.client.WebClientCustomizer;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.oauth2.client.AuthorizedClientServiceOAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientManager;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientProviderBuilder;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.reactive.function.client.ServletOAuth2AuthorizedClientExchangeFilterFunction;
import org.springframework.web.reactive.function.client.WebClient;

/**
 * Конфигурация WebClient для межсервисных вызовов.
 */
@Configuration
@Profile("!contract-test")
public class WebClientConfig {

    /**
     * Создает менеджер OAuth2 клиентов.
     *
     * @param registrations репозиторий регистраций
     * @param clients       сервис авторизованных клиентов
     * @return менеджер OAuth2
     */
    @Bean
    public OAuth2AuthorizedClientManager authorizedClientManager(
            ClientRegistrationRepository registrations,
            OAuth2AuthorizedClientService clients) {
        AuthorizedClientServiceOAuth2AuthorizedClientManager manager =
                new AuthorizedClientServiceOAuth2AuthorizedClientManager(registrations, clients);
        manager.setAuthorizedClientProvider(OAuth2AuthorizedClientProviderBuilder.builder()
                .clientCredentials()
                .build());
        return manager;
    }

    /**
     * Создает builder WebClient с OAuth2 client_credentials и кастомайзерами наблюдаемости.
     *
     * @param manager     менеджер OAuth2
     * @param customizers кастомайзеры WebClient (включая проброс трейсинга)
     * @return builder WebClient
     */
    @Bean
    @LoadBalanced
    public WebClient.Builder webClientBuilder(
            OAuth2AuthorizedClientManager manager,
            ObjectProvider<WebClientCustomizer> customizers) {
        ServletOAuth2AuthorizedClientExchangeFilterFunction oauth2 =
                new ServletOAuth2AuthorizedClientExchangeFilterFunction(manager);
        oauth2.setDefaultClientRegistrationId("keycloak-cc");
        WebClient.Builder builder = WebClient.builder().apply(oauth2.oauth2Configuration());
        customizers.orderedStream().forEach(customizer -> customizer.customize(builder));
        return builder;
    }
}
