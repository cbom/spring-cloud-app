package com.example.claimservice.kafka;

/**
 * PHASE 5 — Event DTO (Data Transfer Object)
 *
 * INTERVIEW CONCEPT: Domain Events / Event-Driven Architecture
 *
 * A domain event represents something that happened in the system.
 * ClaimCreatedEvent = "A claim was successfully created"
 *
 * We serialize this to JSON and send it to Kafka.
 * Fraud-Service (consumer) receives the JSON string.
 *
 * In this prototype, we keep it simple: just the essential facts.
 */
public class ClaimCreatedEvent {

    private Long claimId;
    private String policyNumber;
    private Double amount;
    private String status;

    public ClaimCreatedEvent() {}

    public ClaimCreatedEvent(Long claimId, String policyNumber, Double amount, String status) {
        this.claimId = claimId;
        this.policyNumber = policyNumber;
        this.amount = amount;
        this.status = status;
    }

    public Long getClaimId() { return claimId; }
    public String getPolicyNumber() { return policyNumber; }
    public Double getAmount() { return amount; }
    public String getStatus() { return status; }

    public void setClaimId(Long claimId) { this.claimId = claimId; }
    public void setPolicyNumber(String policyNumber) { this.policyNumber = policyNumber; }
    public void setAmount(Double amount) { this.amount = amount; }
    public void setStatus(String status) { this.status = status; }

    @Override
    public String toString() {
        return "ClaimCreatedEvent{claimId=" + claimId + ", policy='" + policyNumber + "', status='" + status + "'}";
    }
}
