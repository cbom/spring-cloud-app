package com.example.fraudservice.kafka;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * PHASE 5 — Kafka Consumer (Async Event Handler)
 * ================================================
 * INTERVIEW CONCEPT: Event-Driven Architecture / Saga Pattern
 *
 * WHY TWO CHECKS? Sync pre-check vs Async deep analysis:
 * ─────────────────────────────────────────────────────────
 * Phase 3 (Sync Feign call):
 *   - Fast check (milliseconds): "Is this policy number obviously fraudulent?"
 *   - User waits for the result before their claim is created
 *   - Think: simple rule-based check
 *
 * Phase 5 (This Kafka consumer):
 *   - Deep analysis (could take seconds/minutes): "Cross-reference with fraud DB,
 *     run ML model, check external blacklists..."
 *   - Claim is ALREADY SAVED. User got their response. This runs in the background.
 *   - If deep analysis finds fraud, it could trigger a separate "FLAG_CLAIM" event
 *
 * KAFKA CONCEPTS:
 *   - Topic: 'claim-events' — like a message queue channel
 *   - Group ID: 'fraud-group' — identifies this consumer group.
 *     If you run 2 instances of fraud-service, Kafka distributes messages between them
 *   - Offset: Kafka remembers which messages this group has consumed
 *   - auto-offset-reset: earliest = start from beginning if no offset recorded
 *
 * @KafkaListener: Spring registers this method as a Kafka message handler.
 * When a message arrives on 'claim-events', Spring calls this method automatically.
 */
@Component
public class ClaimEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(ClaimEventConsumer.class);

    @KafkaListener(topics = "claim-events", groupId = "fraud-group")
    public void handleClaimCreatedEvent(String message) {
        log.info("====================================================");
        log.info("[Fraud-Service] ASYNC: Received ClaimCreatedEvent from Kafka:");
        log.info("[Fraud-Service] Payload: {}", message);
        log.info("[Fraud-Service] Starting background deep-fraud analysis...");
        // In production: call ML model, cross-reference blacklists, check transaction history
        // If suspicious → publish a "ClaimFlaggedEvent" to another topic
        log.info("[Fraud-Service] Deep analysis complete. No action required.");
        log.info("====================================================");
    }
}
