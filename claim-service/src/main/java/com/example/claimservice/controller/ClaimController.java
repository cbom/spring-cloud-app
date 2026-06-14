package com.example.claimservice.controller;

import com.example.claimservice.model.Claim;
import com.example.claimservice.service.ClaimService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * PHASE 3, 4 — REST API Controller
 * ===================================
 * INTERVIEW CONCEPT: REST Controller (Thin Controller Pattern)
 *
 * Best practice: Controllers should be THIN — only handle HTTP concerns:
 *   - Read request parameters/body
 *   - Delegate ALL business logic to the Service layer
 *   - Wrap the result in an HTTP response
 *
 * Never put business logic here (no DB calls, no Feign calls, no Kafka — all in ClaimService).
 *
 * ─── API Endpoints ──────────────────────────────────────────────────────────
 *
 * POST /api/v1/claims
 *   Request body: { "policyNumber": "POL-2024-001", "amount": 5000.0 }
 *   Response 201: { "id": 1, "policyNumber": "POL-2024-001", "amount": 5000.0, "status": "APPROVED" }
 *
 *   To test circuit breaker: use policyNumber starting with "FRAUD" → status = "FLAGGED"
 *   To test fallback: stop fraud-service first, then POST → status = "REQUIRES_MANUAL_AUDIT"
 *
 * GET /api/v1/claims/{id}
 *   First call → DB hit (you see the log in ClaimService)
 *   Second call → Redis cache hit (no log, faster response)
 *
 * ─── Testing via curl ───────────────────────────────────────────────────────
 *
 * # Via API Gateway (port 8080) — JWT token required:
 * curl -X POST http://localhost:8080/api/v1/claims \
 *   -H "Authorization: Bearer interview-token" \
 *   -H "Content-Type: application/json" \
 *   -d '{"policyNumber":"POL-001","amount":5000}'
 *
 * # Directly to Claim-Service (port 8081) — no JWT:
 * curl -X POST http://localhost:8081/api/v1/claims \
 *   -H "Content-Type: application/json" \
 *   -d '{"policyNumber":"POL-001","amount":5000}'
 *
 * # GET claim (hit twice to see Redis caching):
 * curl http://localhost:8081/api/v1/claims/1
 */
@RestController
@RequestMapping("/api/v1/claims")
public class ClaimController {

    private final ClaimService claimService;

    public ClaimController(ClaimService claimService) {
        this.claimService = claimService;
    }

    @PostMapping
    public ResponseEntity<Claim> createClaim(@RequestBody Claim claim) {
        Claim savedClaim = claimService.createClaim(claim);
        // HTTP 201 Created — standard response code for successful resource creation
        return ResponseEntity.status(HttpStatus.CREATED).body(savedClaim);
    }

    @GetMapping("/{id}")
    public ResponseEntity<Claim> getClaim(@PathVariable Long id) {
        return claimService.getClaimById(id)
                .map(ResponseEntity::ok)                    // found → 200 OK with body
                .orElse(ResponseEntity.notFound().build()); // not found → 404 No Body
    }
}
