package ru.yandex.practicum.gateway.filter;

import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.filter.factory.AbstractGatewayFilterFactory;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

/**
 * Фильтр ретрансляции Bearer JWT-токена в целевые микросервисы.
 */
@Component
public class JwtTokenRelayGatewayFilterFactory
        extends AbstractGatewayFilterFactory<JwtTokenRelayGatewayFilterFactory.Config> {

    /**
     * Создаёт фабрику фильтра Token Relay.
     */
    public JwtTokenRelayGatewayFilterFactory() {
        super(Config.class);
    }

    @Override
    public GatewayFilter apply(Config config) {
        return (exchange, chain) -> ReactiveSecurityContextHolder.getContext()
                .map(ctx -> ctx.getAuthentication())
                .filter(JwtAuthenticationToken.class::isInstance)
                .cast(JwtAuthenticationToken.class)
                .map(jwtAuth -> {
                    String tokenValue = jwtAuth.getToken().getTokenValue();
                    return exchange.mutate()
                            .request(r -> r.headers(h -> h.setBearerAuth(tokenValue)))
                            .build();
                })
                .defaultIfEmpty(exchange)
                .flatMap(chain::filter);
    }

    /**
     * Пустая конфигурация фильтра.
     */
    public static class Config {
    }
}
