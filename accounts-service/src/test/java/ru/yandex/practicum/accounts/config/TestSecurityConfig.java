package ru.yandex.practicum.accounts.config;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;

/**
 * Тестовый декодер JWT, принимающий любой токен без валидации против Keycloak.
 * Используется в профиле {@code test} для интеграционных тестов без запущенного Keycloak.
 */
@Configuration
@Profile("test")
public class TestSecurityConfig {

    /**
     * Test-only JWT decoder that accepts any token without validation against Keycloak.
     * Used in {@code test} profile so integration tests do not require a running Keycloak.
     *
     * @return JWT decoder for test profile
     */
    @Bean
    @Profile("test")
    public JwtDecoder testJwtDecoder() {
        return token -> Jwt.withTokenValue(token)
                .header("alg", "none")
                .claim("preferred_username", "service")
                .claim("scope", "SERVICE ACCOUNTS_WRITE")
                .claim("realm_access", Map.of("roles", List.of("SERVICE", "ACCOUNTS_WRITE")))
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(3600))
                .build();
    }
}
