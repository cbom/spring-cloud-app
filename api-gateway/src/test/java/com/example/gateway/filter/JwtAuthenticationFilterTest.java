package com.example.gateway.filter;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * LEVEL 1: Pure Unit Test for a Reactive (WebFlux) Gateway Filter
 * ================================================================
 * INTERVIEW CONCEPTS:
 *
 * Why is Gateway testing different from normal @WebMvcTest?
 *   → Spring Cloud Gateway is REACTIVE (Project Reactor / WebFlux).
 *   → Uses ServerWebExchange instead of HttpServletRequest/Response.
 *   → Returns Mono<Void> instead of void.
 *   → Cannot use MockMvc (which is for Servlet-based MVC).
 *
 * MockServerHttpRequest / MockServerWebExchange
 *   → Spring's reactive equivalents of MockHttpServletRequest / MockMvcBuilder.
 *   → Part of spring-test — no extra dependencies needed.
 *   → Build a fake reactive HTTP request, wrap it in an exchange, pass to the filter.
 *
 * GatewayFilterChain (lambda)
 *   → In tests, we provide a simple lambda: exchange -> Mono.empty()
 *   → This represents "the rest of the filter chain ran successfully (returned empty Mono)".
 *   → If our filter calls chain.filter(exchange), it means the request was allowed through.
 *
 * StepVerifier (Reactor Test)
 *   → Used to test reactive Mono/Flux streams.
 *   → verifyComplete() → asserts the Mono completed without error (no exception thrown).
 *   → This is the reactive equivalent of assertDoesNotThrow().
 *   → INTERVIEW: "How do you test reactive code?" → StepVerifier from reactor-test.
 *
 * What we verify:
 *   - Valid token → response status NOT 401 (filter passed through)
 *   - Missing token → response status IS 401
 *   - Wrong token → response status IS 401
 */
@DisplayName("JwtAuthenticationFilter — Unit Tests")
class JwtAuthenticationFilterTest {

    private JwtAuthenticationFilter filter;

    // Simple chain implementation: just returns Mono.empty() (chain "succeeded")
    // In a real gateway: chain = the next filter + routing logic
    private final GatewayFilterChain allowAllChain = exchange -> Mono.empty();

    @BeforeEach
    void setUp() {
        filter = new JwtAuthenticationFilter();
    }

    @Test
    @DisplayName("should ALLOW request when valid Bearer token is provided")
    void filter_withValidToken_shouldPassThrough() {
        // GIVEN — build a fake reactive HTTP request with the correct token
        MockServerHttpRequest request = MockServerHttpRequest
                .get("/api/v1/claims")
                .header(HttpHeaders.AUTHORIZATION, "Bearer interview-token")
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        // WHEN — run the filter
        Mono<Void> result = filter.filter(exchange, allowAllChain);

        // THEN — filter completed without error
        StepVerifier.create(result)
                .verifyComplete();

        // Status code should NOT be set to 401 (null means filter didn't reject the request)
        assertThat(exchange.getResponse().getStatusCode()).isNotEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @DisplayName("should REJECT with 401 when Authorization header is missing")
    void filter_withMissingToken_shouldReturn401() {
        // GIVEN — request with NO Authorization header
        MockServerHttpRequest request = MockServerHttpRequest
                .get("/api/v1/claims")
                // intentionally no .header(Authorization) call
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        // WHEN
        Mono<Void> result = filter.filter(exchange, allowAllChain);

        // THEN — filter sets 401 and completes (doesn't forward to downstream)
        StepVerifier.create(result)
                .verifyComplete();

        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @DisplayName("should REJECT with 401 when token value is wrong")
    void filter_withWrongToken_shouldReturn401() {
        MockServerHttpRequest request = MockServerHttpRequest
                .get("/api/v1/claims")
                .header(HttpHeaders.AUTHORIZATION, "Bearer completely-wrong-token")
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        Mono<Void> result = filter.filter(exchange, allowAllChain);

        StepVerifier.create(result).verifyComplete();
        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @DisplayName("should REJECT with 401 when 'Bearer' prefix is missing (just the token value)")
    void filter_withMissingBearerPrefix_shouldReturn401() {
        // INTERVIEW: Real JWT validators also check "Bearer " prefix — not just the token value
        MockServerHttpRequest request = MockServerHttpRequest
                .get("/api/v1/claims")
                .header(HttpHeaders.AUTHORIZATION, "interview-token")  // missing "Bearer " prefix
                .build();
        MockServerWebExchange exchange = MockServerWebExchange.from(request);

        Mono<Void> result = filter.filter(exchange, allowAllChain);

        StepVerifier.create(result).verifyComplete();
        assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @DisplayName("getOrder should return -1 (runs before all other filters)")
    void getOrder_shouldReturnNegativeOne() {
        // INTERVIEW: "Why return -1?" → Ordered.HIGHEST_PRECEDENCE = Integer.MIN_VALUE
        // -1 ensures security filter runs FIRST before routing/other filters
        assertThat(filter.getOrder()).isEqualTo(-1);
    }
}
