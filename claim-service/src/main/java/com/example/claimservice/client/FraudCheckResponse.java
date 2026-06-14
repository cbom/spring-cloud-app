package com.example.claimservice.client;

/**
 * DTO that mirrors the JSON response from Fraud-Service's pre-check endpoint.
 *
 * INTERVIEW CONCEPT: Contract Between Services
 *   - Fraud-Service returns JSON: {"policyNumber": "POL123", "safe": true}
 *   - OpenFeign deserializes that JSON into THIS class automatically
 *   - Both services define their own copy of this DTO (avoids tight coupling)
 *   - In larger systems: a shared "commons" library would hold this DTO
 */
public class FraudCheckResponse {

    private String policyNumber;
    private boolean safe;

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
