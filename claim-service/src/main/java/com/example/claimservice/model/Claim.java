package com.example.claimservice.model;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import java.io.Serializable;

/**
 * INTERVIEW CONCEPT: JPA Entity
 *
 * @Entity   → Marks this class as a database table row.
 * @Id       → Primary key field.
 * @GeneratedValue → DB auto-generates the ID (auto-increment).
 *
 * Why Serializable?
 *   Redis stores Java objects. When @Cacheable saves a Claim to Redis,
 *   Spring serializes it to bytes. Claim must implement Serializable for this to work.
 *
 * H2 (in-memory DB):
 *   - Data is wiped when the app restarts — perfect for prototypes
 *   - H2 console: http://localhost:8081/h2-console (JDBC URL: jdbc:h2:mem:claimdb)
 *
 * Status field values:
 *   "APPROVED"             → Fraud pre-check passed (fraud-service said safe=true)
 *   "FLAGGED"              → Fraud pre-check failed (fraud-service said safe=false)
 *   "REQUIRES_MANUAL_AUDIT" → Fraud-service was DOWN; circuit breaker fallback triggered
 */
@Entity
public class Claim implements Serializable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String policyNumber;  // e.g. "POL-2024-001" or "FRAUD-001" (triggers flag)
    private Double amount;        // claim amount in dollars
    private String status;        // APPROVED | FLAGGED | REQUIRES_MANUAL_AUDIT

    // No-arg constructor required by JPA
    public Claim() {}

    public Long getId() { return id; }
    public String getPolicyNumber() { return policyNumber; }
    public Double getAmount() { return amount; }
    public String getStatus() { return status; }

    public void setId(Long id) { this.id = id; }
    public void setPolicyNumber(String policyNumber) { this.policyNumber = policyNumber; }
    public void setAmount(Double amount) { this.amount = amount; }
    public void setStatus(String status) { this.status = status; }

    @Override
    public String toString() {
        return "Claim{id=" + id + ", policy='" + policyNumber + "', amount=" + amount + ", status='" + status + "'}";
    }
}
