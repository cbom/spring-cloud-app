package com.example.fraudservice.kafka;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;

/**
 * LEVEL 1: Pure JUnit 5 Unit Test (No Spring, No Mockito)
 * =========================================================
 * INTERVIEW CONCEPTS:
 *
 * When to use pure JUnit without Mockito?
 *   → When the class under test has NO external dependencies to mock.
 *   → ClaimEventConsumer only logs the message — no DB, no HTTP, no return value.
 *   → Simplest possible test: "does the method run without throwing an exception?"
 *
 * assertDoesNotThrow()
 *   → Verifies that a method completes normally (no exception thrown).
 *   → Useful for void methods with side effects (like logging) that are hard to assert on.
 *
 * @BeforeEach
 *   → Runs before each @Test method. Creates a fresh instance every time.
 *   → Think of it as JUnit's "setUp" (old JUnit 4 style: @Before).
 *
 * JUnit 5 vs JUnit 4 Quick Reference (common interview question):
 *   JUnit 4              →  JUnit 5 (Jupiter)
 *   @Before              →  @BeforeEach
 *   @After               →  @AfterEach
 *   @BeforeClass         →  @BeforeAll
 *   @AfterClass          →  @AfterAll
 *   @Ignore              →  @Disabled
 *   @RunWith             →  @ExtendWith
 *   Assert.assertEquals  →  Assertions.assertEquals (or AssertJ's assertThat)
 *
 * For Kafka consumers in production:
 *   - Use @EmbeddedKafka (spring-kafka-test) to spin up a real Kafka broker in-process
 *   - Publish a message to the embedded Kafka, verify the consumer receives and processes it
 *   - This prototype uses a simple unit test to keep dependencies minimal
 */
@DisplayName("ClaimEventConsumer — Unit Tests")
class ClaimEventConsumerTest {

    private ClaimEventConsumer consumer;

    @BeforeEach
    void setUp() {
        // No Spring context — just create the class directly
        consumer = new ClaimEventConsumer();
    }

    @Test
    @DisplayName("handleClaimCreatedEvent: should process a valid JSON event without throwing")
    void handleClaimCreatedEvent_validMessage_shouldNotThrow() {
        String validJsonEvent = """
                {
                    "claimId": 1,
                    "policyNumber": "POL-001",
                    "amount": 5000.0,
                    "status": "APPROVED"
                }
                """;

        // Consumer just logs — verify no exception is thrown
        assertDoesNotThrow(() -> consumer.handleClaimCreatedEvent(validJsonEvent));
    }

    @Test
    @DisplayName("handleClaimCreatedEvent: should handle empty message without throwing")
    void handleClaimCreatedEvent_emptyMessage_shouldNotThrow() {
        // Edge case: what if Kafka sends an empty or malformed message?
        assertDoesNotThrow(() -> consumer.handleClaimCreatedEvent(""));
    }

    @Test
    @DisplayName("handleClaimCreatedEvent: should handle null-like string gracefully")
    void handleClaimCreatedEvent_unusualMessage_shouldNotThrow() {
        assertDoesNotThrow(() -> consumer.handleClaimCreatedEvent("unexpected-format"));
    }
}
