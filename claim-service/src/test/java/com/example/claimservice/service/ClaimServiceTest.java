package com.example.claimservice.service;

import com.example.claimservice.client.FraudCheckResponse;
import com.example.claimservice.client.FraudServiceClient;
import com.example.claimservice.kafka.ClaimCreatedEvent;
import com.example.claimservice.kafka.ClaimKafkaProducer;
import com.example.claimservice.model.Claim;
import com.example.claimservice.repository.ClaimRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.*;

/**
 * LEVEL 1: Pure Unit Test with Mockito
 * ======================================
 * INTERVIEW CONCEPTS:
 *
 * @ExtendWith(MockitoExtension.class)
 *   → Activates Mockito annotations. No Spring context = FASTEST tests.
 *   → @Mock / @InjectMocks only work when this extension is active.
 *
 * @Mock → Creates a fake/stub of the dependency. No real code runs.
 *   → All methods return defaults (null, 0, false) unless you stub them.
 *
 * @InjectMocks → Creates a REAL instance of ClaimService, injecting the @Mock fields.
 *   → NOTE: @CircuitBreaker and @Retry annotations are AOP-based.
 *           In pure unit tests there is NO Spring proxy, so these annotations
 *           are ignored. We test pure business logic here.
 *           To test circuit breaker behavior → use @SpringBootTest.
 *
 * given(...).willReturn(...) → BDD style stubbing (same as when(...).thenReturn())
 *   → BDD = Behavior Driven Development. "Given this setup, when called, return..."
 *
 * ArgumentCaptor → Captures the argument passed to a mock method so you can assert on it.
 *   → Useful when you want to verify WHAT was sent to Kafka, not just that it was called.
 *
 * verify(...) → Asserts that a mock method was called (with optional argument matchers).
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("ClaimService — Unit Tests")
class ClaimServiceTest {

    @Mock
    private ClaimRepository claimRepository;

    @Mock
    private FraudServiceClient fraudServiceClient;

    @Mock
    private ClaimKafkaProducer kafkaProducer;

    @InjectMocks
    private ClaimService claimService;

    private Claim sampleClaim;

    @BeforeEach
    void setUp() {
        sampleClaim = new Claim();
        sampleClaim.setPolicyNumber("POL-2024-001");
        sampleClaim.setAmount(5000.0);
    }

    // ──────────────────────────────────────────────────────────────────────
    // Happy Path Tests
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("createClaim: should set status APPROVED when fraud service returns safe=true")
    void createClaim_whenFraudCheckPasses_shouldReturnApprovedClaim() {
        // GIVEN — stub the dependencies
        FraudCheckResponse fraudResponse = new FraudCheckResponse("POL-2024-001", true);
        given(fraudServiceClient.preCheck("POL-2024-001")).willReturn(fraudResponse);

        Claim savedClaim = new Claim();
        savedClaim.setId(1L);
        savedClaim.setPolicyNumber("POL-2024-001");
        savedClaim.setAmount(5000.0);
        savedClaim.setStatus("APPROVED");
        given(claimRepository.save(any(Claim.class))).willReturn(savedClaim);

        // WHEN — call the real method
        Claim result = claimService.createClaim(sampleClaim);

        // THEN — assert the outcome
        assertThat(result.getStatus()).isEqualTo("APPROVED");
        assertThat(result.getId()).isEqualTo(1L);

        // Verify Feign was called once with the correct policy number
        verify(fraudServiceClient, times(1)).preCheck("POL-2024-001");

        // Verify claim was persisted
        verify(claimRepository, times(1)).save(any(Claim.class));

        // Verify Kafka event was published after successful save
        verify(kafkaProducer, times(1)).sendClaimCreatedEvent(any(ClaimCreatedEvent.class));
    }

    @Test
    @DisplayName("createClaim: should set status FLAGGED when fraud service returns safe=false")
    void createClaim_whenFraudCheckFails_shouldReturnFlaggedClaim() {
        // GIVEN — Fraud service detects a suspicious policy
        FraudCheckResponse fraudResponse = new FraudCheckResponse("FRAUD-999", false);
        given(fraudServiceClient.preCheck("FRAUD-999")).willReturn(fraudResponse);

        sampleClaim.setPolicyNumber("FRAUD-999");

        Claim savedClaim = new Claim();
        savedClaim.setStatus("FLAGGED");
        given(claimRepository.save(any(Claim.class))).willReturn(savedClaim);

        // WHEN
        Claim result = claimService.createClaim(sampleClaim);

        // THEN
        assertThat(result.getStatus()).isEqualTo("FLAGGED");
        verify(kafkaProducer, times(1)).sendClaimCreatedEvent(any());
    }

    @Test
    @DisplayName("createClaim: should capture and verify the Kafka event content")
    void createClaim_shouldPublishCorrectKafkaEvent() {
        // INTERVIEW CONCEPT: ArgumentCaptor — inspect what was passed to the mock
        FraudCheckResponse fraudResponse = new FraudCheckResponse("POL-001", true);
        given(fraudServiceClient.preCheck(any())).willReturn(fraudResponse);

        Claim savedClaim = new Claim();
        savedClaim.setId(42L);
        savedClaim.setPolicyNumber("POL-001");
        savedClaim.setAmount(1500.0);
        savedClaim.setStatus("APPROVED");
        given(claimRepository.save(any())).willReturn(savedClaim);

        sampleClaim.setPolicyNumber("POL-001");
        claimService.createClaim(sampleClaim);

        // Capture the exact ClaimCreatedEvent that was sent to Kafka
        ArgumentCaptor<ClaimCreatedEvent> eventCaptor = ArgumentCaptor.forClass(ClaimCreatedEvent.class);
        verify(kafkaProducer).sendClaimCreatedEvent(eventCaptor.capture());

        ClaimCreatedEvent capturedEvent = eventCaptor.getValue();
        assertThat(capturedEvent.getClaimId()).isEqualTo(42L);
        assertThat(capturedEvent.getPolicyNumber()).isEqualTo("POL-001");
        assertThat(capturedEvent.getStatus()).isEqualTo("APPROVED");
    }

    // ──────────────────────────────────────────────────────────────────────
    // Fallback / Circuit Breaker Tests
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("fraudFallback: should save claim with REQUIRES_MANUAL_AUDIT when circuit breaker triggers")
    void fraudFallback_shouldSaveClaimWithManualAuditStatus() {
        // INTERVIEW: We test the fallback method DIRECTLY because @CircuitBreaker
        // is an AOP proxy — it only activates in a Spring context (@SpringBootTest).
        // Testing the fallback method directly = testing the business logic (what happens on failure).

        // GIVEN — simulate what Resilience4j would pass to the fallback
        RuntimeException simulatedException = new RuntimeException("Connection refused: fraud-service down");

        Claim savedClaim = new Claim();
        savedClaim.setStatus("REQUIRES_MANUAL_AUDIT");
        given(claimRepository.save(any(Claim.class))).willReturn(savedClaim);

        // WHEN — call the fallback method directly
        Claim result = claimService.fraudFallback(sampleClaim, simulatedException);

        // THEN
        assertThat(result.getStatus()).isEqualTo("REQUIRES_MANUAL_AUDIT");

        // Verify: Kafka event NOT sent in fallback (fraud check was not confirmed)
        verify(kafkaProducer, never()).sendClaimCreatedEvent(any());

        // Verify: claim IS still saved (graceful degradation)
        verify(claimRepository, times(1)).save(sampleClaim);
    }

    // ──────────────────────────────────────────────────────────────────────
    // Caching Tests (getClaimById)
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("getClaimById: should return claim wrapped in Optional when found")
    void getClaimById_whenExists_shouldReturnOptionalWithClaim() {
        // INTERVIEW: @Cacheable is also AOP-based — won't activate in pure unit test.
        // We test the core logic: does it call the repository and return correct data?

        Claim existing = new Claim();
        existing.setId(1L);
        existing.setStatus("APPROVED");
        given(claimRepository.findById(1L)).willReturn(Optional.of(existing));

        Optional<Claim> result = claimService.getClaimById(1L);

        assertThat(result).isPresent();
        assertThat(result.get().getId()).isEqualTo(1L);
        verify(claimRepository, times(1)).findById(1L);
    }

    @Test
    @DisplayName("getClaimById: should return empty Optional when claim not found")
    void getClaimById_whenNotExists_shouldReturnEmpty() {
        given(claimRepository.findById(999L)).willReturn(Optional.empty());

        Optional<Claim> result = claimService.getClaimById(999L);

        assertThat(result).isEmpty();
    }
}
