package com.example.fraudservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * PHASE 3 — Fraud Service
 * ========================
 * INTERVIEW CONCEPT: Microservice with Eureka Registration
 *
 * This service has two responsibilities:
 *   1. SYNC: Exposes GET /api/v1/fraud/pre-check/{policyNumber}
 *      → Called synchronously by Claim-Service via OpenFeign (fast check)
 *
 *   2. ASYNC: Consumes 'claim-events' Kafka topic (Phase 5)
 *      → Triggered AFTER the claim is saved (background deep analysis)
 *
 * Registration with Eureka is AUTOMATIC — no special annotation needed in
 * Spring Cloud 2023.0.x. Just having eureka-client on the classpath + the
 * spring.application.name set is enough.
 *
 * When this service starts, it registers as "FRAUD-SERVICE" in Eureka.
 * Claim-Service's Feign client then discovers it by that name.
 */
@SpringBootApplication
public class FraudServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(FraudServiceApplication.class, args);
    }
}
