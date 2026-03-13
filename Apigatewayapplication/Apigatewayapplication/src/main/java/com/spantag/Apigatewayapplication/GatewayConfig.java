package com.spantag.Apigatewayapplication;

import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import reactor.core.publisher.Mono;

@Configuration
public class GatewayConfig {

    /**
     * Handles CORS preflight (OPTIONS) at the gateway level.
     * For actual requests, we let the Origin header pass through unchanged
     * so the downstream service (auth on 9090) can validate it properly.
     *
     * DO NOT add Access-Control-Allow-Origin here for non-OPTIONS requests —
     * that causes "multiple CORS header" errors in the browser when the
     * downstream service also sets it.
     */
    @Bean
    @Order(-2)
    public GlobalFilter corsPreflightFilter() {
        return (exchange, chain) -> {
            ServerHttpRequest request = exchange.getRequest();

            // Only intercept OPTIONS preflight — let all other requests pass through
            if (request.getMethod() == HttpMethod.OPTIONS) {
                ServerHttpResponse response = exchange.getResponse();
                HttpHeaders headers = response.getHeaders();

                String origin = request.getHeaders().getFirst(HttpHeaders.ORIGIN);
                if (origin != null) {
                    headers.set(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, origin);
                    headers.set(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS, "true");
                    headers.set(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS,
                            "GET, POST, PUT, DELETE, OPTIONS");
                    headers.set(HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS,
                            "Content-Type, Authorization, X-Requested-With, Accept, Origin");
                    headers.set(HttpHeaders.ACCESS_CONTROL_MAX_AGE, "3600");
                }

                response.setStatusCode(HttpStatus.OK);
                return response.setComplete(); // short-circuit — don't forward to downstream
            }

            return chain.filter(exchange); // pass through with original headers intact
        };
    }

    @Bean
    @Order(-1)
    public GlobalFilter loggingFilter() {
        return (exchange, chain) -> {
            ServerHttpRequest request = exchange.getRequest();
            System.out.printf("[GATEWAY] %s %s  Origin: %s%n",
                    request.getMethod(),
                    request.getURI(),
                    request.getHeaders().getFirst(HttpHeaders.ORIGIN));
            return chain.filter(exchange).then(Mono.fromRunnable(() -> {
                ServerHttpResponse response = exchange.getResponse();
                System.out.printf("[GATEWAY] Response status: %s%n",
                        response.getStatusCode());
            }));
        };
    }
}