package com.example.claimservice.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

/**
 * PHASE 3 — OpenFeign Declarative HTTP Client
 * =============================================
 * INTERVIEW CONCEPT: OpenFeign — Write an Interface, Spring Generates the HTTP Client
 *
 * Traditional HTTP call (without Feign):
 *   RestTemplate rt = new RestTemplate();
 *   String url = "http://fraud-service/api/v1/fraud/pre-check/" + policyNumber;
 *   FraudCheckResponse response = rt.getForObject(url, FraudCheckResponse.class);
 *
 * With OpenFeign (this approach):
 *   - You declare WHAT to call (interface + annotations), not HOW
 *   - Spring generates the HTTP client code at runtime
 *   - Service discovery is automatic: name = "FRAUD-SERVICE" → Eureka resolves to actual URL
 *   - Load balancing is automatic: if 2 fraud-service instances exist, Feign round-robins
 *
 * @FeignClient(name = "FRAUD-SERVICE")
 *   → name must match spring.application.name in fraud-service's application.yml
 *   → Spring Cloud LoadBalancer (via Eureka) resolves the name to an actual host:port
 *
 * The method signature mirrors the fraud-service controller's endpoint exactly.
 */
@FeignClient(name = "FRAUD-SERVICE")
public interface FraudServiceClient {

    // Maps to: GET http://FRAUD-SERVICE/api/v1/fraud/pre-check/{policyNumber}
    // Feign replaces {policyNumber} in the URL with the method argument value
    @GetMapping("/api/v1/fraud/pre-check/{policyNumber}")
    FraudCheckResponse preCheck(@PathVariable("policyNumber") String policyNumber);
}
