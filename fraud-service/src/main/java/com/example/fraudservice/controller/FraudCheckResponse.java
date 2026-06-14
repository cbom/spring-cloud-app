package com.example.fraudservice.controller;

/**
 * DTO (Data Transfer Object) — the JSON response body for the fraud pre-check endpoint.
 *
 * INTERVIEW CONCEPT: DTOs vs Entities
 *   - DTO: Plain object used to transfer data over HTTP (JSON in/out)
 *   - Entity: Object mapped to a database table (@Entity)
 *   - Best practice: never expose your entity directly over the API
 *
 * This record serializes to: {"policyNumber": "POL123", "safe": true}
 */
public class FraudCheckResponse {

    private String policyNumber;
    private boolean safe;

    // No-arg constructor needed for Jackson JSON serialization
    public FraudCheckResponse() {}

    public FraudCheckResponse(String policyNumber, boolean safe) {
        this.policyNumber = policyNumber;
        this.safe = safe;
    }

    public String getPolicyNumber() { return policyNumber; }
    public boolean isSafe() { return safe; }
    public void setPolicyNumber(String policyNumber) { this.policyNumber = policyNumber; }
    public void setSafe(boolean safe) { this.safe = safe; }
}
