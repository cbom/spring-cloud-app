package com.example.claimservice.kafka;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

/**
 * PHASE 5 — Kafka Producer
 * =========================
 * INTERVIEW CONCEPT: Message Producer (Publish / Publish-Subscribe Pattern)
 *
 * KafkaTemplate is Spring's wrapper around the Kafka producer client.
 * It handles:
 *   - Connecting to the Kafka broker
 *   - Serializing the message
 *   - Partitioning (which partition in the topic to write to)
 *
 * Why send to Kafka AFTER saving?
 *   The claim is already persisted. We now fire-and-forget the event.
 *   Fraud-Service picks it up asynchronously at its own pace — completely decoupled.
 *
 * INTERVIEW: What if Kafka is down?
 *   → sendAsync returns a CompletableFuture. We log the error but don't roll back
 *     the claim (the core business operation succeeded). This is an acceptable trade-off.
 *     For stricter guarantees: use Kafka transactions or the Outbox Pattern.
 */
@Component
public class ClaimKafkaProducer {

    private static final Logger log = LoggerFactory.getLogger(ClaimKafkaProducer.class);
    private static final String TOPIC = "claim-events";

    // KafkaTemplate<String, String>: key=String, value=String
    // We serialize ClaimCreatedEvent to a JSON string ourselves (simple and transparent)
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final ObjectMapper objectMapper;  // Jackson — converts Java object to JSON string

    public ClaimKafkaProducer(KafkaTemplate<String, String> kafkaTemplate, ObjectMapper objectMapper) {
        this.kafkaTemplate = kafkaTemplate;
        this.objectMapper = objectMapper;
    }

    public void sendClaimCreatedEvent(ClaimCreatedEvent event) {
        try {
            // Serialize the event POJO to a JSON string
            String message = objectMapper.writeValueAsString(event);
            log.info("[Claim-Service] Publishing to Kafka topic '{}': {}", TOPIC, message);

            // send() is async — returns immediately. Kafka delivers in the background.
            // The Fraud-Service consumer will receive this message.
            kafkaTemplate.send(TOPIC, String.valueOf(event.getClaimId()), message);

        } catch (JsonProcessingException e) {
            log.error("[Claim-Service] Failed to serialize ClaimCreatedEvent: {}", e.getMessage());
        }
    }
}
