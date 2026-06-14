package com.example.claimservice.service;

import com.example.claimservice.client.FraudCheckResponse;
import com.example.claimservice.client.FraudServiceClient;
import com.example.claimservice.kafka.ClaimCreatedEvent;
import com.example.claimservice.kafka.ClaimKafkaProducer;
import com.example.claimservice.model.Claim;
import com.example.claimservice.repository.ClaimRepository;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * PHASE 3, 4, 5 — Claim Service (Business Logic Layer)
 * =======================================================
 * This class is the heart of the application — it orchestrates:
 *   1. Sync fraud pre-check via OpenFeign (Phase 3)
 *   2. Circuit Breaker + Retry protection (Phase 4)
 *   3. Redis caching for GET operations (Phase 4)
 *   4. Kafka event publishing after successful save (Phase 5)
 */
@Service
public class ClaimService {

    private static final Logger log = LoggerFactory.getLogger(ClaimService.class);

    private final ClaimRepository claimRepository;
    private final FraudServiceClient fraudServiceClient;
    private final ClaimKafkaProducer kafkaProducer;

    // Constructor injection (preferred over @Autowired field injection)
    public ClaimService(ClaimRepository claimRepository,
                        FraudServiceClient fraudServiceClient,
                        ClaimKafkaProducer kafkaProducer) {
        this.claimRepository = claimRepository;
        this.fraudServiceClient = fraudServiceClient;
        this.kafkaProducer = kafkaProducer;
    }

    /**
     * PHASE 3 + 4: Create a claim with fraud check and resilience
     * ─────────────────────────────────────────────────────────────
     *
     * @CircuitBreaker — Wraps this method. Tracks failures.
     *   - CLOSED state (normal): calls pass through
     *   - If failure rate > 50% in last 5 calls → switches to OPEN
     *   - OPEN state: immediately calls fraudFallback WITHOUT trying fraud-service (fail fast)
     *   - After 10 seconds in OPEN → switches to HALF-OPEN, tries one real call
     *   - If that call succeeds → back to CLOSED
     *   fallbackMethod = the method to call when circuit is OPEN or call throws exception
     *
     * @Retry — Retries on exception BEFORE the circuit breaker counts a failure.
     *   - Tries up to 3 times with 500ms between attempts
     *   - If all retries fail → circuit breaker records one failure, calls fallback
     *
     * Think of it like: Retry → CircuitBreaker (outermost)
     */
    @CircuitBreaker(name = "fraudCheck", fallbackMethod = "fraudFallback")
    @Retry(name = "fraudCheck")
    public Claim createClaim(Claim claim) {
        log.info("[Claim-Service] Calling Fraud-Service for policy: {}", claim.getPolicyNumber());

        // PHASE 3: Feign HTTP call → resolves FRAUD-SERVICE via Eureka → calls fraud controller
        FraudCheckResponse fraudResponse = fraudServiceClient.preCheck(claim.getPolicyNumber());
        log.info("[Claim-Service] Fraud pre-check result: safe={}", fraudResponse.isSafe());

        // Set claim status based on fraud check result
        claim.setStatus(fraudResponse.isSafe() ? "APPROVED" : "FLAGGED");

        // Save to H2 in-memory DB
        Claim savedClaim = claimRepository.save(claim);
        log.info("[Claim-Service] Claim saved: {}", savedClaim);

        // PHASE 5: Publish event to Kafka — fraud-service consumer will pick this up
        ClaimCreatedEvent event = new ClaimCreatedEvent(
                savedClaim.getId(),
                savedClaim.getPolicyNumber(),
                savedClaim.getAmount(),
                savedClaim.getStatus()
        );
        kafkaProducer.sendClaimCreatedEvent(event);

        return savedClaim;
    }

    /**
     * FALLBACK METHOD — Called when circuit breaker trips OR fraud-service throws an exception.
     * ──────────────────────────────────────────────────────────────────────────────────────────
     * INTERVIEW CONCEPT: Graceful Degradation
     *
     * Instead of returning HTTP 500 to the user, we degrade gracefully:
     *   - Still save the claim (business continuity)
     *   - Mark it "REQUIRES_MANUAL_AUDIT" (a human will review later)
     *
     * Signature RULES:
     *   - Same method name prefix + "Fallback"
     *   - Same parameters as the original method PLUS the Exception parameter at the end
     *   - Same return type as the original method
     */
    public Claim fraudFallback(Claim claim, Exception ex) {
        log.warn("[Claim-Service] FALLBACK triggered. Fraud-Service unavailable: {}", ex.getMessage());
        log.warn("[Claim-Service] Saving claim with REQUIRES_MANUAL_AUDIT status.");

        claim.setStatus("REQUIRES_MANUAL_AUDIT");
        // Save even though fraud check failed — claim is not lost
        return claimRepository.save(claim);
        // Note: we do NOT publish Kafka event in fallback — only when fraud check confirmed
    }

    /**
     * PHASE 4: Get a claim by ID with Redis caching
     * ───────────────────────────────────────────────
     * @Cacheable(value = "claims", key = "#id")
     *
     * How it works:
     *   - First call: Spring calls this method, gets from DB, stores result in Redis under key "claims::1"
     *   - Second call with same ID: Spring sees the key in Redis → RETURNS CACHED VALUE, method NOT called
     *   - You'll see the log "Fetching from DB" only on the FIRST call per ID
     *
     * Interview: What is the cache key?
     *   → Redis key = "claims::1" (value name + "::" + the @id parameter)
     *
     * Interview: When does the cache expire?
     *   → Configured in application.yml: spring.cache.redis.time-to-live = 60 seconds
     *
     * Interview: How to invalidate cache when a claim is updated?
     *   → Add @CacheEvict(value = "claims", key = "#id") on the update method
     */
    @Cacheable(value = "claims", key = "#id")
    public Optional<Claim> getClaimById(Long id) {
        log.info("[Claim-Service] Cache MISS — fetching claim {} from DATABASE", id);
        // If you call GET /api/v1/claims/1 twice, you only see this log ONCE.
        // The second call returns from Redis cache (no DB hit).
        return claimRepository.findById(id);
    }
}
