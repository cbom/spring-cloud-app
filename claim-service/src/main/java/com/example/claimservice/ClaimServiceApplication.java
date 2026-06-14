package com.example.claimservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cloud.openfeign.EnableFeignClients;

/**
 * PHASE 3, 4, 5 — Claim Service (Core Domain)
 * =============================================
 * INTERVIEW CONCEPTS demonstrated in this service:
 *
 * @EnableFeignClients (Phase 3)
 *   → Scans for @FeignClient interfaces and auto-generates HTTP client implementations.
 *   → Without this, FraudServiceClient would just be an interface — nothing calling it.
 *
 * @EnableCaching (Phase 4)
 *   → Enables Spring's cache abstraction. Combined with @Cacheable on service methods,
 *     Spring intercepts method calls and returns cached results (from Redis) on repeated calls.
 *   → Without this, @Cacheable annotations on methods are silently ignored.
 *
 * STARTUP ORDER matters:
 *   1. docker compose up -d          (Kafka + Redis running)
 *   2. Start config-server            (port 8888)
 *   3. Start eureka-server            (port 8761)
 *   4. Start fraud-service            (port 8082 — registers with Eureka)
 *   5. Start claim-service            (port 8081 — registers with Eureka, discovers fraud-service)
 *   6. Start api-gateway              (port 8080 — routes incoming traffic)
 */
@SpringBootApplication
@EnableFeignClients
@EnableCaching
public class ClaimServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(ClaimServiceApplication.class, args);
    }
}
