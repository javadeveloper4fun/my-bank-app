package ru.yandex.practicum.cash.config;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.client.OAuth2AuthorizedClientService;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;

/**
 * Тестовая конфигурация безопасности: JWT-декодер, принимающий любой токен
 * без валидации против Keycloak, и моки OAuth2-компонентов.
 * Используется в тестах, чтобы не поднимать Keycloak.
 */
@Configuration
public class TestSecurityConfig {

    /**
     * Тестовый JWT-декодер, принимающий любой токен без валидации против Keycloak.
     *
     * @return JWT-декодер для тестов
     */
    @Bean
    public JwtDecoder testJwtDecoder() {
        return token -> Jwt.withTokenValue(token)
                .header("alg", "none")
                .claim("preferred_username", "service")
                .claim("scope", "SERVICE CASH_WRITE")
                .claim("realm_access", Map.of("roles", List.of("SERVICE", "CASH_WRITE")))
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(3600))
                .build();
    }

    /**
     * Мок ClientRegistrationRepository, чтобы тесты не требовали реальной конфигурации OAuth2-клиента.
     *
     * @return мок ClientRegistrationRepository
     */
    @Bean
    public ClientRegistrationRepository clientRegistrationRepository() {
        return org.mockito.Mockito.mock(ClientRegistrationRepository.class);
    }

    /**
     * Мок OAuth2AuthorizedClientService, чтобы тесты не требовали реальной конфигурации OAuth2-клиента.
     *
     * @return мок OAuth2AuthorizedClientService
     */
    @Bean
    public OAuth2AuthorizedClientService oAuth2AuthorizedClientService() {
        return org.mockito.Mockito.mock(OAuth2AuthorizedClientService.class);
    }
}
