package ru.yandex.practicum.gateway.filter;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.GatewayFilter;
import org.springframework.cloud.gateway.filter.factory.AbstractGatewayFilterFactory;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.stereotype.Component;

/**
 * Фильтр перенаправления Bearer JWT-токена в целевые сервисы.
 */
@Component
public class JwtTokenRelayGatewayFilterFactory
        extends AbstractGatewayFilterFactory<JwtTokenRelayGatewayFilterFactory.Config> {

    private static final Logger LOG = LoggerFactory.getLogger(JwtTokenRelayGatewayFilterFactory.class);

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
                    LOG.debug("Ретрансляция JWT для пользователя={}, path={}",
                            jwtAuth.getName(), exchange.getRequest().getURI().getPath());
                    String tokenValue = jwtAuth.getToken().getTokenValue();
                    return exchange.mutate()
                            .request(r -> r.headers(h -> h.setBearerAuth(tokenValue)))
                            .build();
                })
                .defaultIfEmpty(exchange)
                .flatMap(chain::filter);
    }

    /**
     * Класс конфигурации фильтра.
     */
    public static class Config {
    }
}
