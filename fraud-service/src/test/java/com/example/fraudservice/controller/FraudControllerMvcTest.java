package com.example.fraudservice.controller;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * LEVEL 2: @WebMvcTest for FraudController
 * ==========================================
 * INTERVIEW CONCEPTS:
 *
 * FraudController has NO service layer dependency (logic is directly in the controller).
 * So @WebMvcTest here is VERY clean — no @MockBean needed.
 * This is a great pattern for simple read-only controllers.
 *
 * Tests focus on:
 *   - @PathVariable correctly bound from URL to method parameter
 *   - JSON response structure (jsonPath assertions)
 *   - Business rule: policy starting with "FRAUD" → safe=false
 *   - HTTP 200 status for all valid requests
 *
 * jsonPath("$.safe") — JSONPath syntax:
 *   $          = root of the JSON document
 *   $.safe     = field "safe" at root level
 *   $.nested.x = nested field
 *   $[0].id    = first element of a JSON array
 */
@WebMvcTest(FraudController.class)
@DisplayName("FraudController — MVC Slice Tests")
class FraudControllerMvcTest {

    @Autowired
    private MockMvc mockMvc;

    // ── Business Rule Tests ────────────────────────────────────────────────

    @Test
    @DisplayName("GET /pre-check/POL-001 → safe=true for a normal policy")
    void preCheck_normalPolicy_shouldReturnSafeTrue() throws Exception {
        mockMvc.perform(get("/api/v1/fraud/pre-check/POL-2024-001"))
                .andDo(print())
                .andExpect(status().isOk())
                .andExpect(content().contentType("application/json"))
                .andExpect(jsonPath("$.policyNumber").value("POL-2024-001"))
                .andExpect(jsonPath("$.safe").value(true));
    }

    @Test
    @DisplayName("GET /pre-check/FRAUD-999 → safe=false for policy starting with FRAUD")
    void preCheck_fraudPolicy_shouldReturnSafeFalse() throws Exception {
        // INTERVIEW: Tests the core business rule — "FRAUD" prefix = unsafe
        mockMvc.perform(get("/api/v1/fraud/pre-check/FRAUD-999"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.policyNumber").value("FRAUD-999"))
                .andExpect(jsonPath("$.safe").value(false));
    }

    @Test
    @DisplayName("GET /pre-check/fraud-lowercase → case-insensitive fraud detection")
    void preCheck_lowercaseFraudPrefix_shouldReturnSafeFalse() throws Exception {
        // Tests that toUpperCase() in controller handles both "fraud" and "FRAUD"
        mockMvc.perform(get("/api/v1/fraud/pre-check/fraud-lowercase"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.safe").value(false));
    }

    @Test
    @DisplayName("GET /pre-check/FRAUDULENT-CLAIM → safe=false — any FRAUD prefix")
    void preCheck_anyFraudPrefixPolicy_shouldReturnSafeFalse() throws Exception {
        mockMvc.perform(get("/api/v1/fraud/pre-check/FRAUDULENT-CLAIM"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.safe").value(false));
    }

    @Test
    @DisplayName("GET /pre-check/XYZ → policyNumber in response matches path variable")
    void preCheck_shouldEchoBackThePolicyNumber() throws Exception {
        // Verifies the controller correctly returns the policyNumber in the response DTO
        mockMvc.perform(get("/api/v1/fraud/pre-check/XYZ-POLICY"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.policyNumber").value("XYZ-POLICY"));
    }
}
