package com.example.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * PHASE 2 — API Gateway
 * ======================
 * INTERVIEW CONCEPT: API Gateway Pattern
 *
 * The API Gateway is the SINGLE ENTRY POINT for all external traffic.
 *
 * Why use it?
 *   - Clients (mobile app, frontend) call ONE URL: http://localhost:8080
 *   - Gateway routes requests to the right microservice based on URL path
 *   - Cross-cutting concerns (security, logging, rate limiting) live HERE,
 *     not duplicated across every microservice
 *
 * What happens on a request?
 *   1. Client → POST http://localhost:8080/api/v1/claims
 *   2. JwtAuthenticationFilter checks the Bearer token → rejects if invalid
 *   3. Gateway routes to lb://CLAIM-SERVICE → asks Eureka for CLAIM-SERVICE instances
 *   4. Forwards request to claim-service (e.g., http://localhost:8081/api/v1/claims)
 *   5. Response flows back to client
 *
 * Note: No @EnableDiscoveryClient needed in Spring Cloud 2023.0.x —
 * auto-configuration handles it when the eureka-client jar is on the classpath.
 */
@SpringBootApplication
public class ApiGatewayApplication {
    public static void main(String[] args) {
        SpringApplication.run(ApiGatewayApplication.class, args);
    }
}
