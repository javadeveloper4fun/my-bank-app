package ru.yandex.practicum.mybankfront.config;

import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.ClientRegistrationRepository;
import org.springframework.security.oauth2.client.registration.InMemoryClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;

/**
 * Регистрация OAuth2-клиента Keycloak с явным end_session_endpoint для RP-initiated logout.
 */
@Configuration
public class OAuth2ClientRegistrationConfig {

    /**
     * Создаёт репозиторий OAuth2-клиентов с метаданными logout endpoint.
     *
     * @param clientId          идентификатор клиента
     * @param clientSecret      секрет клиента
     * @param redirectUri       URI перенаправления после входа
     * @param scope             запрашиваемые scope
     * @param authorizationUri  URI авторизации
     * @param tokenUri          URI получения токена
     * @param jwkSetUri         URI набора JWK
     * @param userInfoUri       URI userinfo
     * @param userNameAttribute атрибут имени пользователя
     * @param endSessionUri     URI завершения сессии Keycloak
     * @return репозиторий регистраций клиентов
     */
    @Bean
    public ClientRegistrationRepository clientRegistrationRepository(
            @Value("${spring.security.oauth2.client.registration.keycloak.client-id}") String clientId,
            @Value("${spring.security.oauth2.client.registration.keycloak.client-secret}") String clientSecret,
            @Value("${spring.security.oauth2.client.registration.keycloak.redirect-uri}") String redirectUri,
            @Value("${spring.security.oauth2.client.registration.keycloak.scope}") String scope,
            @Value("${spring.security.oauth2.client.provider.keycloak.authorization-uri}") String authorizationUri,
            @Value("${spring.security.oauth2.client.provider.keycloak.token-uri}") String tokenUri,
            @Value("${spring.security.oauth2.client.provider.keycloak.jwk-set-uri}") String jwkSetUri,
            @Value("${spring.security.oauth2.client.provider.keycloak.user-info-uri}") String userInfoUri,
            @Value("${spring.security.oauth2.client.provider.keycloak.user-name-attribute}") String userNameAttribute,
            @Value("${spring.security.oauth2.client.provider.keycloak.end-session-uri}") String endSessionUri) {
        ClientRegistration keycloak = ClientRegistration.withRegistrationId("keycloak")
                .clientId(clientId)
                .clientSecret(clientSecret)
                .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
                .redirectUri(redirectUri)
                .scope(scope.split("\\s*,\\s*"))
                .authorizationUri(authorizationUri)
                .tokenUri(tokenUri)
                .jwkSetUri(jwkSetUri)
                .userInfoUri(userInfoUri)
                .userNameAttributeName(userNameAttribute)
                .providerConfigurationMetadata(Map.of("end_session_endpoint", endSessionUri))
                .build();
        return new InMemoryClientRegistrationRepository(keycloak);
    }
}
