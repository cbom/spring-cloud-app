package com.example.fraudservice.controller;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * PHASE 3 — Fraud Pre-Check Endpoint
 * =====================================
 * INTERVIEW CONCEPT: Synchronous Inter-Service Communication (Request/Response)
 *
 * This endpoint is the TARGET of Claim-Service's Feign client call.
 * When claim-service calls FraudServiceClient.preCheck("POL123"),
 * it ultimately hits THIS controller method.
 *
 * Flow:
 *   Claim-Service → [OpenFeign] → Eureka lookup → Fraud-Service → here
 *
 * Rule (simplified):
 *   - Policy number starts with "FRAUD" → unsafe (red flag)
 *   - Everything else → safe
 *
 * TO TEST CIRCUIT BREAKER (Phase 4): Stop fraud-service and POST a claim.
 * The Feign call will fail, circuit breaker triggers the fallback.
 */
@RestController
@RequestMapping("/api/v1/fraud")
public class FraudController {

    private static final Logger log = LoggerFactory.getLogger(FraudController.class);

    @GetMapping("/pre-check/{policyNumber}")
    public FraudCheckResponse preCheck(@PathVariable String policyNumber) {
        log.info("[Fraud-Service] Running quick pre-check for policy: {}", policyNumber);

        // Simple business rule: policy numbers starting with "FRAUD" are flagged
        boolean isSafe = !policyNumber.toUpperCase().startsWith("FRAUD");

        log.info("[Fraud-Service] Pre-check result for {}: safe={}", policyNumber, isSafe);
        return new FraudCheckResponse(policyNumber, isSafe);
    }
}
