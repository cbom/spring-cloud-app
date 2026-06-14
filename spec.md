# Project Specification: Enterprise Spring Cloud Claim Architecture

## 1. Project Overview
Build a comprehensive Spring Boot 3.x microservices ecosystem demonstrating full Spring Cloud capabilities. This sandbox expands a Kafka/Redis/Resilience4j foundation by integrating centralized configuration, service discovery, API gateway routing, and synchronous Inter-API communication via OpenFeign.

## 2. Architecture Topology & Port Mapping
The ecosystem consists of five Spring Boot applications and infrastructure containers:
1. **Config-Server (Port 8888):** Centralized Spring Cloud Config server fetching properties from the local classpath or Git.
2. **Eureka-Server (Port 8761):** Spring Cloud Netflix Eureka Service Registry.
3. **API-Gateway (Port 8080):** Spring Cloud Gateway acting as the single entry point, handling routing and stateless JWT security.
4. **Claim-Service (Port 8081/Dynamic):** Core domain. Registers with Eureka, uses OpenFeign, Redis, and Kafka.
5. **Fraud-Service (Port 8082/Dynamic):** Core domain. Registers with Eureka, exposes a sync API, and consumes async Kafka events.

**Infrastructure Dependencies (Docker Compose):**
- Confluent Kafka & Zookeeper
- Redis

## 3. Technology Stack & Cloud Patterns
- **Framework:** Spring Boot 3.2.x & Spring Cloud 2023.0.x
- **Service Registry:** Eureka
- **API Gateway:** Spring Cloud Gateway
- **Inter-API Comms:** Spring Cloud OpenFeign (with client-side load balancing)
- **Security:** JWT Validation at the API Gateway layer (Edge Security Pattern)
- **Resilience:** Resilience4j applied to OpenFeign clients
- **Caching & Async:** Spring Data Redis, Spring Kafka

---

## 4. Implementation Phases (AI Execution Plan)

### Phase 1: Infrastructure & Cloud Control Plane
1. Generate a `docker-compose.yml` for Kafka, Zookeeper, and Redis.
2. Bootstrap **Config-Server**: Add `@EnableConfigServer`. Create a `config-repo` directory with shared `application.yml` configurations for the ecosystem.
3. Bootstrap **Eureka-Server**: Add `@EnableEurekaServer`. Configure it to not register with itself.

### Phase 2: Edge Layer (API Gateway & Security)
1. Bootstrap **API-Gateway**: Add Spring Cloud Gateway and Eureka Client dependencies.
2. Configure dynamic routing in the Gateway's `application.yml` to route `/api/v1/claims/**` to the `CLAIM-SERVICE` via Eureka (`lb://CLAIM-SERVICE`).
3. Implement a global `JwtAuthenticationFilter` in the Gateway. It must intercept incoming requests, validate a dummy JWT Bearer token, and block unauthorized traffic before it reaches downstream services.

### Phase 3: Core Domain Services & Synchronous Inter-API (OpenFeign)
1. Bootstrap **Fraud-Service**: Add `@EnableDiscoveryClient`. Expose a simple GET endpoint `/api/v1/fraud/pre-check/{policyNumber}` returning a safe/unsafe boolean.
2. Bootstrap **Claim-Service**: Add `@EnableDiscoveryClient` and `@EnableFeignClients`. 
3. Inside `Claim-Service`, create a Feign Client interface `FraudServiceClient` that maps to the `FRAUD-SERVICE` Eureka application name.
4. Create a POST endpoint `/api/v1/claims` in `Claim-Service`. Before processing the claim, use the Feign Client to synchronously call the Fraud Service's pre-check endpoint.

### Phase 4: Resilience4j & Redis Caching Integration
1. In `Claim-Service`, wrap the `FraudServiceClient` call with a Resilience4j `@CircuitBreaker` and `@Retry`. 
2. If the Fraud-Service is down, the Fallback method should allow the claim to proceed but mark it with a "REQUIRES_MANUAL_AUDIT" flag.
3. Implement a GET endpoint `/api/v1/claims/{id}` in `Claim-Service`. 
4. Annotate this GET method with Spring Data Redis `@Cacheable` to demonstrate distributed caching.

### Phase 5: Asynchronous Saga & Event-Driven Cleanup
1. In `Claim-Service`, configure a Kafka Producer. After the synchronous Feign call succeeds and the claim is saved, publish a `ClaimCreatedEvent` to a Kafka topic `claim-events`.
2. In `Fraud-Service`, configure a Kafka Consumer to listen to `claim-events`. 
3. The Fraud Service should log the consumed event, simulating a heavy, asynchronous deep-dive background fraud analysis that operates independently of the initial fast synchronous pre-check.