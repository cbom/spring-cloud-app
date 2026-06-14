package com.example.gateway.filter;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * PHASE 2 — JWT Authentication Filter (Edge Security)
 * =====================================================
 * INTERVIEW CONCEPT: Edge Security / JWT Validation at the Gateway
 *
 * JWT (JSON Web Token) Flow in Production:
 *   1. User logs in → Auth Server issues a signed JWT token
 *   2. Client sends the JWT in every request: Authorization: Bearer <token>
 *   3. Gateway validates the JWT signature (no DB lookup needed — stateless!)
 *   4. If valid, request passes through to microservices
 *   5. Microservices TRUST the gateway — they don't re-validate the token
 *
 * What this prototype does (simplified for learning):
 *   - Checks that the Authorization header exists and equals "Bearer interview-token"
 *   - Returns HTTP 401 Unauthorized if token is missing or wrong
 *   - In production: use JJWT library to verify cryptographic signature
 *
 * GlobalFilter = applied to EVERY route through the gateway.
 * Ordered = controls filter execution order (lower number = runs first).
 *
 * KEY INTERVIEW POINT: Gateway uses WebFlux (reactive). So instead of
 * HttpServletRequest, we use ServerWebExchange. Instead of returning void,
 * we return Mono<Void> (reactive publisher).
 */
@Component
public class JwtAuthenticationFilter implements GlobalFilter, Ordered {

    private static final Logger log = LoggerFactory.getLogger(JwtAuthenticationFilter.class);

    // In a real system, this would be a cryptographic signature check using
    // the public key from your Identity Provider (e.g., Keycloak, Okta, Auth0).
    // For this prototype, we use a hardcoded dummy token to demonstrate the pattern.
    private static final String VALID_TOKEN = "Bearer interview-token";

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String path = exchange.getRequest().getPath().value();
        log.info("[Gateway] Incoming request: {} {}", exchange.getRequest().getMethod(), path);

        // Read the Authorization header from the incoming HTTP request
        String authHeader = exchange.getRequest().getHeaders().getFirst(HttpHeaders.AUTHORIZATION);

        // Validate: header must exist and match our expected token
        if (authHeader == null || !authHeader.equals(VALID_TOKEN)) {
            log.warn("[Gateway] BLOCKED — missing or invalid token. Header: {}", authHeader);
            // Set HTTP 401 and complete the request (don't forward to downstream service)
            exchange.getResponse().setStatusCode(HttpStatus.UNAUTHORIZED);
            return exchange.getResponse().setComplete();  // Mono<Void> = "I'm done, no body"
        }

        log.info("[Gateway] Token valid. Forwarding to downstream service...");
        // Token is valid — pass the request to the next filter in the chain,
        // which will eventually route it to the target microservice
        return chain.filter(exchange);
    }

    @Override
    public int getOrder() {
        // -1 = run this filter BEFORE all other gateway filters
        // This ensures security check happens first
        return -1;
    }
}
