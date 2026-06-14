package com.example.claimservice.repository;

import com.example.claimservice.model.Claim;
import org.springframework.data.jpa.repository.JpaRepository;

/**
 * INTERVIEW CONCEPT: Spring Data JPA Repository
 *
 * JpaRepository<Claim, Long> auto-provides:
 *   save(claim)        → INSERT or UPDATE
 *   findById(id)       → SELECT by primary key → returns Optional<Claim>
 *   findAll()          → SELECT all rows
 *   deleteById(id)     → DELETE by primary key
 *
 * NO SQL NEEDED. Spring generates the implementation at runtime.
 * For custom queries, you can add methods like:
 *   List<Claim> findByStatus(String status);
 *   → Spring auto-generates: SELECT * FROM claim WHERE status = ?
 */
public interface ClaimRepository extends JpaRepository<Claim, Long> {
    // All basic CRUD methods inherited from JpaRepository
    // Add custom query methods here if needed
}
