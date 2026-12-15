package ru.yandex.practicum.transfer.config;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;

/**
 * Тестовая конфигурация безопасности: JWT-декодер, принимающий любой токен
 * без валидации против Keycloak.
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
                .claim("scope", "SERVICE TRANSFER_WRITE")
                .claim("realm_access", Map.of("roles", List.of("SERVICE", "TRANSFER_WRITE")))
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(3600))
                .build();
    }
}
