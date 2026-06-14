package com.example.claimservice.controller;

import com.example.claimservice.model.Claim;
import com.example.claimservice.service.ClaimService;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.Optional;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * LEVEL 2: Spring MVC Slice Test with MockMvc
 * =============================================
 * INTERVIEW CONCEPTS:
 *
 * @WebMvcTest(ClaimController.class)
 *   → Loads ONLY the web layer (controllers, filters, exception handlers).
 *   → Does NOT load: @Service, @Repository, JPA, Kafka, Redis, Feign — nothing else.
 *   → Much faster than @SpringBootTest because it's a "slice" — loads a subset of context.
 *   → All beans that ClaimController depends on must be provided via @MockBean.
 *
 * @MockBean
 *   → Creates a Mockito mock AND registers it as a Spring Bean in the test context.
 *   → Replaces the real ClaimService bean. (Compare: @Mock only creates a mock — no Spring context)
 *
 * MockMvc
 *   → Simulates HTTP requests without starting a real HTTP server.
 *   → Tests: URL mapping, HTTP method, request body deserialization, response status, response JSON.
 *
 * Test Layers Being Verified:
 *   @PostMapping mapping ✓  |  Request body parsing ✓  |  HTTP status codes ✓
 *   JSON serialization ✓    |  @PathVariable binding ✓  |  404 when Optional.empty() ✓
 */
@WebMvcTest(ClaimController.class)
@DisplayName("ClaimController — MVC Slice Tests")
class ClaimControllerMvcTest {

    @Autowired
    private MockMvc mockMvc;

    // @MockBean: creates a mock AND registers it as a Spring bean (required by @WebMvcTest)
    @MockBean
    private ClaimService claimService;

    @Autowired
    private ObjectMapper objectMapper;  // Jackson — converts objects to/from JSON

    // ──────────────────────────────────────────────────────────────────────
    // POST /api/v1/claims
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("POST /api/v1/claims → 201 Created with APPROVED status")
    void createClaim_shouldReturn201_withApprovedStatus() throws Exception {
        // GIVEN — prepare request body and stub service
        Claim requestBody = new Claim();
        requestBody.setPolicyNumber("POL-001");
        requestBody.setAmount(5000.0);

        Claim savedClaim = new Claim();
        savedClaim.setId(1L);
        savedClaim.setPolicyNumber("POL-001");
        savedClaim.setAmount(5000.0);
        savedClaim.setStatus("APPROVED");

        given(claimService.createClaim(any(Claim.class))).willReturn(savedClaim);

        // WHEN & THEN — perform HTTP call and assert response
        mockMvc.perform(
                    post("/api/v1/claims")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(requestBody))
                )
                .andDo(print())  // prints the full request/response to console — great for debugging
                .andExpect(status().isCreated())                          // HTTP 201
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.id").value(1))                    // JSON: $.id == 1
                .andExpect(jsonPath("$.policyNumber").value("POL-001"))
                .andExpect(jsonPath("$.status").value("APPROVED"));
    }

    @Test
    @DisplayName("POST /api/v1/claims → 201 Created with REQUIRES_MANUAL_AUDIT (fallback scenario)")
    void createClaim_whenFallback_shouldReturn201_withManualAuditStatus() throws Exception {
        Claim requestBody = new Claim();
        requestBody.setPolicyNumber("POL-002");
        requestBody.setAmount(1000.0);

        Claim fallbackClaim = new Claim();
        fallbackClaim.setId(2L);
        fallbackClaim.setPolicyNumber("POL-002");
        fallbackClaim.setStatus("REQUIRES_MANUAL_AUDIT");

        given(claimService.createClaim(any(Claim.class))).willReturn(fallbackClaim);

        mockMvc.perform(
                    post("/api/v1/claims")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(requestBody))
                )
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("REQUIRES_MANUAL_AUDIT"));
    }

    // ──────────────────────────────────────────────────────────────────────
    // GET /api/v1/claims/{id}
    // ──────────────────────────────────────────────────────────────────────

    @Test
    @DisplayName("GET /api/v1/claims/1 → 200 OK when claim exists")
    void getClaim_whenFound_shouldReturn200() throws Exception {
        Claim existing = new Claim();
        existing.setId(1L);
        existing.setPolicyNumber("POL-001");
        existing.setAmount(5000.0);
        existing.setStatus("APPROVED");

        given(claimService.getClaimById(1L)).willReturn(Optional.of(existing));

        mockMvc.perform(get("/api/v1/claims/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.status").value("APPROVED"));
    }

    @Test
    @DisplayName("GET /api/v1/claims/999 → 404 Not Found when claim does not exist")
    void getClaim_whenNotFound_shouldReturn404() throws Exception {
        // INTERVIEW: Controller uses Optional<Claim>.map().orElse(404)
        // When service returns empty Optional, controller returns 404 — test this mapping!
        given(claimService.getClaimById(999L)).willReturn(Optional.empty());

        mockMvc.perform(get("/api/v1/claims/999"))
                .andExpect(status().isNotFound());
    }
}
