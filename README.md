# Spring Cloud Microservices — Interview Preparation Guide

> **Goal:** Understand the *why* behind each technology, not just the *how*.
> Every section includes the core concept, the problem it solves, and interview talking points.

---

## Architecture Overview

```
                          ┌─────────────────────────────────────┐
                          │         External Client              │
                          │    (Postman / curl / Frontend)       │
                          └──────────────────┬──────────────────┘
                                             │  HTTP :8080
                                             ▼
                          ┌──────────────────────────────────────┐
                          │           API GATEWAY (8080)         │
                          │  ┌─────────────────────────────┐    │
                          │  │  JwtAuthenticationFilter    │    │
                          │  │  (validates Bearer token)   │    │
                          │  └────────────┬────────────────┘    │
                          │               │ lb://CLAIM-SERVICE  │
                          └───────────────┼──────────────────────┘
                                          │
              ┌───────────────────────────┼──────────────────────────┐
              │   EUREKA SERVER (8761)    │                          │
              │   Service Registry        │ discovers CLAIM-SERVICE   │
              │   "Who is where?"         │                          │
              └───────────────────────────┼──────────────────────────┘
                                          │
                     ┌────────────────────▼──────────────────────┐
                     │          CLAIM SERVICE (8081)             │
                     │                                           │
                     │  POST /api/v1/claims                      │
                     │    1. @CircuitBreaker + @Retry ─────────► │──► FRAUD SERVICE (8082)
                     │       [Feign HTTP call]                   │    GET /pre-check/{policy}
                     │    2. Save to H2 DB                       │
                     │    3. @Cacheable on GET                   │◄─► REDIS (6379)
                     │    4. Publish ClaimCreatedEvent ─────────►│──► KAFKA (9092)
                     │                                           │         │
                     └───────────────────────────────────────────┘         │
                                                                           ▼
                     ┌───────────────────────────────────────────┐
                     │          FRAUD SERVICE (8082)             │
                     │                                           │
                     │  @KafkaListener → ClaimEventConsumer      │
                     │  (background deep-fraud analysis)         │
                     └───────────────────────────────────────────┘

              ┌────────────────────────────────────────────────────┐
              │           CONFIG SERVER (8888)                     │
              │   Serves shared config to all services on startup  │
              │   config-repo/application.yml → Eureka URL, Kafka  │
              └────────────────────────────────────────────────────┘
```

---

## Services & Ports

| Service        | Port | Role                                                   |
|----------------|------|--------------------------------------------------------|
| Config-Server  | 8888 | Centralized configuration for all services             |
| Eureka-Server  | 8761 | Service registry — services register and discover here |
| API-Gateway    | 8080 | Single entry point — JWT security + routing            |
| Claim-Service  | 8081 | Core domain — create and retrieve insurance claims     |
| Fraud-Service  | 8082 | Fraud check (sync) + deep analysis (async Kafka)       |

**Infrastructure (Docker):**

| Component  | Port | Purpose                              |
|------------|------|--------------------------------------|
| Kafka      | 9092 | Async message broker                 |
| Zookeeper  | 2181 | Kafka cluster coordinator            |
| Redis      | 6379 | Distributed in-memory cache          |

---

## How to Run

### Prerequisites
- Java 17+
- Maven 3.8+
- Docker Desktop

### Step 1 — Start Infrastructure

```bash
docker compose up -d
```

### Step 2 — Start Services (in order, separate terminals)

```bash
# Terminal 1
cd config-server && mvn spring-boot:run

# Terminal 2 (wait for config-server to start)
cd eureka-server && mvn spring-boot:run

# Terminal 3 & 4 (either order)
cd fraud-service && mvn spring-boot:run
cd claim-service && mvn spring-boot:run

# Terminal 5
cd api-gateway && mvn spring-boot:run
```

### Step 3 — Verify Startup

| Check                                 | Expected                                      |
|---------------------------------------|-----------------------------------------------|
| `http://localhost:8888/application/default` | Returns shared config JSON            |
| `http://localhost:8761`               | Eureka dashboard — all services registered    |
| `http://localhost:8081/h2-console`    | H2 DB console (JDBC: `jdbc:h2:mem:claimdb`)  |

---

## API Testing Guide

### Test the Full Flow via Gateway (JWT Required)

```bash
# ── POST a claim (happy path) ──────────────────────────────────────────────
curl -X POST http://localhost:8080/api/v1/claims \
  -H "Authorization: Bearer interview-token" \
  -H "Content-Type: application/json" \
  -d '{"policyNumber": "POL-2024-001", "amount": 5000}'

# Expected: HTTP 201, status="APPROVED"

# ── POST a fraudulent claim ────────────────────────────────────────────────
curl -X POST http://localhost:8080/api/v1/claims \
  -H "Authorization: Bearer interview-token" \
  -H "Content-Type: application/json" \
  -d '{"policyNumber": "FRAUD-001", "amount": 99999}'

# Expected: HTTP 201, status="FLAGGED"

# ── Test JWT security — no token ───────────────────────────────────────────
curl -X POST http://localhost:8080/api/v1/claims \
  -H "Content-Type: application/json" \
  -d '{"policyNumber": "POL-001", "amount": 100}'

# Expected: HTTP 401 Unauthorized

# ── GET a claim (first call = DB, second call = Redis cache) ───────────────
curl http://localhost:8081/api/v1/claims/1
curl http://localhost:8081/api/v1/claims/1
# Watch claim-service logs: "Cache MISS" appears only on the first call

# ── Test Circuit Breaker: stop fraud-service, then POST ───────────────────
# 1. Stop fraud-service (Ctrl+C on its terminal)
# 2. Run the POST curl above (3 retry attempts, then fallback)
# Expected: HTTP 201, status="REQUIRES_MANUAL_AUDIT"
```

---

## Concept Deep Dive — Interview Q&A

---

### 1. Spring Cloud Config Server

**What problem does it solve?**
> Without Config Server: 5 services × N config values = N*5 files to update for one change.
> With Config Server: one change in `config-repo/application.yml`, all services pick it up.

**How does it work?**
1. Config-Server starts and exposes HTTP endpoints (e.g., `GET /application/default`)
2. Each client service sends a request on startup: *"Give me config for 'claim-service' on 'default' profile"*
3. Config-Server reads the YAML file and returns the properties as JSON
4. Client merges them with its own `application.yml`

**Key annotation:** `@EnableConfigServer`

**Key config in clients:** `spring.config.import: optional:configserver:http://localhost:8888`

**Interview question:** *"What does 'native' profile mean in Config-Server?"*
> It tells Config-Server to load config files from the local classpath/filesystem
> instead of a Git repository. Git profile is more common in production.

**Interview question:** *"How do you refresh config without restarting services?"*
> Add `spring-boot-starter-actuator` + expose `/actuator/refresh`. Call it via POST to
> reload `@RefreshScope`-annotated beans. Or use Spring Cloud Bus (Kafka/RabbitMQ)
> to broadcast refresh to all instances at once.

---

### 2. Eureka — Service Discovery

**What problem does it solve?**
> Services run on dynamic IPs/ports in cloud environments. You can't hardcode
> `http://192.168.1.5:8082` — the address changes after every restart.

**Two sides of Service Discovery:**

| Role | Description |
|------|-------------|
| **Server** (`@EnableEurekaServer`) | The registry — stores the address book |
| **Client** (auto, via jar on classpath) | Each service registers itself on startup |

**Client-side vs Server-side load balancing:**
- **Client-side** (Eureka + Spring Cloud LoadBalancer): The caller asks the registry for all instances, picks one itself, and makes the HTTP call. Resilient — no single load balancer bottleneck.
- **Server-side** (traditional): A load balancer (nginx, HAProxy) in front intercepts and routes. The client just calls the load balancer.

**Key config:**
```yaml
# In Eureka Server only — prevents self-registration loop:
eureka.client.register-with-eureka: false
eureka.client.fetch-registry: false
```

---

### 3. API Gateway Pattern

**What problem does it solve?**
> Without a gateway: every client must know every service's address.
> Security, logging, and rate limiting must be implemented in every service.

**Responsibilities of the Gateway:**
1. **Routing** — `/api/v1/claims/**` → CLAIM-SERVICE
2. **Security** — JWT validation before downstream services see the request
3. **Cross-cutting concerns** — logging, rate limiting, request transformation

**Key concept — `lb://` prefix:**
```yaml
uri: lb://CLAIM-SERVICE   # 'lb' = load balanced
```
Gateway asks Eureka for all CLAIM-SERVICE instances, applies round-robin, forwards.

**GlobalFilter vs GatewayFilter:**
- `GlobalFilter` → applies to ALL routes (used for security, logging)
- `GatewayFilter` → applies to specific routes only (e.g., add a header to one route)

**Interview question:** *"What's the difference between Spring Cloud Gateway and Zuul?"*
> Zuul 1 is Servlet-based (blocking I/O). Spring Cloud Gateway is WebFlux-based
> (non-blocking, reactive). Spring Cloud Gateway handles more concurrent connections
> with fewer threads. Zuul 2 is also non-blocking but Spring discontinued its support.

---

### 4. OpenFeign — Declarative HTTP Client

**What problem does it solve?**
> Without Feign, inter-service calls require verbose boilerplate:
> `RestTemplate`, URL concatenation, error handling, manual serialization.

**With Feign — you write an interface:**
```java
@FeignClient(name = "FRAUD-SERVICE")
public interface FraudServiceClient {
    @GetMapping("/api/v1/fraud/pre-check/{policyNumber}")
    FraudCheckResponse preCheck(@PathVariable("policyNumber") String policyNumber);
}
```
Spring generates the full HTTP client at runtime. The `name` is resolved via Eureka.

**How does load balancing happen?**
> Feign + Spring Cloud LoadBalancer + Eureka work together:
> 1. Feign sees `name = "FRAUD-SERVICE"`
> 2. Spring Cloud LoadBalancer asks Eureka for all FRAUD-SERVICE instances
> 3. Picks one instance (round-robin by default)
> 4. Makes the HTTP call to that instance's address

**Interview question:** *"What happens if the Feign call throws an exception?"*
> Feign wraps non-2xx responses in a `FeignException`. Resilience4j's `@Retry`
> intercepts it and retries. If all retries fail, `@CircuitBreaker` calls the fallback.

---

### 5. Resilience4j — Circuit Breaker Pattern

**What problem does it solve?**
> Without a circuit breaker: if Fraud-Service is slow/down, Claim-Service waits
> for each call to timeout, threads pile up, eventually Claim-Service crashes too.
> This is called a **Cascading Failure**.

**The Three Circuit Breaker States:**

```
    CLOSED ──(failure rate > 50%)──► OPEN ──(10 seconds pass)──► HALF-OPEN
      ▲                                                                │
      └──────────────(call succeeds)──────────────────────────────────┘
                                    │
                              (call fails)
                                    │
                                    ▼
                                  OPEN
```

| State | Behavior |
|-------|----------|
| **CLOSED** | Normal operation. Calls pass through. |
| **OPEN** | Circuit is blown. Calls immediately go to fallback (no attempt made). Fast-fail. |
| **HALF-OPEN** | Testing recovery. One call allowed. If OK → CLOSED. If fails → OPEN again. |

**@Retry vs @CircuitBreaker — order of execution:**
```
Request → @Retry (try 3 times) → @CircuitBreaker (count failures) → Fallback
```
Retry happens INSIDE the circuit breaker. If all retries fail = 1 failure recorded.

**Fallback method rules (must memorize):**
1. Same method name + "Fallback" suffix (or configured via `fallbackMethod`)
2. Same parameters as original + `Exception` added at the end
3. Same return type

**Interview question:** *"What is the difference between Circuit Breaker and Retry?"*
> Retry = "Try again immediately." Circuit Breaker = "Stop trying for a while." They complement each other: Retry handles transient failures (network blip), Circuit Breaker handles prolonged outages (service is truly down for 10 minutes).

---

### 6. Redis — Distributed Caching

**What problem does it solve?**
> Same GET /claims/1 called 1000 times/second = 1000 DB queries.
> Cache the result in Redis: 1 DB query + 999 Redis reads (microseconds).

**`@Cacheable` flow:**
```
GET /claims/1
    ↓
@Cacheable checks Redis key "claims::1"
    ↓
EXISTS?
  YES → Return cached Claim (no DB hit, method body not executed)
  NO  → Execute method → query DB → store result in Redis → return
```

**Cache Levels (interview Q):**

| Level | Example | Speed | Scope |
|-------|---------|-------|-------|
| L1 — In-process | `@Cacheable` with `cache.type=simple` (HashMap) | Nanoseconds | Single instance |
| L2 — Distributed | Redis / Memcached | Microseconds | All instances share it |
| L3 — CDN / HTTP | Browser cache, Varnish | Milliseconds | Geography-distributed |

**Why distributed cache matters for microservices:**
> If 3 instances of Claim-Service run, an in-memory cache is per-instance.
> Instance A caches claim 1, but Instance B (serving the next request) has no cache.
> Redis is shared: all instances read/write the same cache.

**Key annotations:**
- `@Cacheable` — Read from cache; populate if miss
- `@CacheEvict` — Remove entry on update/delete (cache invalidation)
- `@CachePut` — Always update cache on write

**Cache invalidation — the hard problem:**
> "There are only two hard things in Computer Science: cache invalidation and naming things." — Phil Karlton
> Strategy: Set a short TTL (60 seconds) + `@CacheEvict` on update endpoints.

---

### 7. Kafka — Event-Driven Architecture

**What problem does it solve?**
> Synchronous calls create tight coupling. If Fraud-Service is slow, Claim-Service is slow.
> Kafka decouples services: Claim-Service fires an event and moves on.
> Fraud-Service processes it whenever it can.

**Core Kafka Concepts:**

| Concept | Definition |
|---------|------------|
| **Topic** | A named channel (like a mailbox category) — `claim-events` |
| **Producer** | Publishes messages to a topic |
| **Consumer** | Reads messages from a topic |
| **Consumer Group** | Multiple consumers sharing load. Each message → one consumer in group |
| **Partition** | Topic split into partitions for parallelism. More partitions = more consumers |
| **Offset** | Position in partition. Kafka remembers where each consumer group stopped. |

**Why sync + async in the same flow?**
```
POST /claims
  1. [SYNC, < 100ms] Feign → Fraud pre-check (quick rule-based check) → User waits
  2. Claim saved → user gets HTTP 201 response
  3. [ASYNC, unbounded] Kafka → Fraud deep analysis (ML model, blacklists) → Runs in background
```
The user doesn't wait for deep analysis. It runs independently.

**Exactly-once vs At-least-once delivery:**
> - At-least-once (default): Message may be delivered multiple times. Consumer should be idempotent.
> - Exactly-once: Kafka transactions. Higher overhead.

**`auto-offset-reset: earliest` vs `latest`:**
> - `earliest`: Consumer reads from the beginning of the topic (good for new services catching up)
> - `latest`: Consumer only reads messages arriving after it starts (good for real-time only)

---

### 8. JWT — Stateless Authentication

**What is JWT?**
> JSON Web Token: a self-contained, cryptographically signed token.
> Format: `Header.Payload.Signature` (Base64-encoded, dot-separated)

**Why stateless?**
> No session lookup in DB needed. The server validates the signature using a public key.
> Scales horizontally — any server instance can validate any token.

**Flow in this project:**
```
1. [Not implemented — concept only] User logs in → Auth Server signs JWT → returns token
2. Client adds to every request: Authorization: Bearer <token>
3. API Gateway's JwtAuthenticationFilter validates the signature
4. Valid → pass to microservice. Invalid → HTTP 401.
5. Microservices TRUST the gateway — no re-validation needed.
```

**Interview question:** *"What's the difference between JWT and OAuth2?"*
> OAuth2 is an **authorization protocol** (who can access what).
> JWT is a **token format** (how to encode the authorization data).
> OAuth2 commonly USES JWTs as its token format (access tokens).
> They are often used together (e.g., Keycloak issues OAuth2 JWTs).

**Interview question:** *"What are JWT's weaknesses?"*
> 1. Can't revoke a token before expiry (stateless = no blocklist by default)
> 2. Payload is Base64-encoded (readable but not encrypted — don't put secrets in it)
> 3. Short expiry + refresh tokens mitigate revocation issues

---

## Testing Strategy — Which Test When?

```
            ┌──────────────────────────────────────────────────────┐
            │              TEST PYRAMID                            │
            │                                                      │
            │                    ▲                                 │
            │                   / \      @SpringBootTest           │
            │                  / E2E\    Full context, slow,       │
            │                 /──────\   tests everything together │
            │                /        \                            │
            │               / Integr.  \ @WebMvcTest, @DataJpaTest │
            │              / Slice Test \ Only one layer, medium   │
            │             /──────────────\                         │
            │            /               \                         │
            │           /  Unit Tests     \ @ExtendWith(Mockito)   │
            │          /   (Most tests!)   \ Fast, isolated, most  │
            │         /─────────────────────\                      │
            └──────────────────────────────────────────────────────┘
```

| Test Type | Annotation | Spring Context | Speed | Tests |
|-----------|-----------|----------------|-------|-------|
| Unit | `@ExtendWith(MockitoExtension.class)` | None | Fastest | Business logic, pure Java |
| MVC Slice | `@WebMvcTest` | Web layer only | Fast | URLs, HTTP status, JSON |
| JPA Slice | `@DataJpaTest` | JPA layer only | Fast | SQL, entity mapping, queries |
| Integration | `@SpringBootTest` | Full context | Slow | Whole flow, real beans |

**This project's tests:**

| File | Type | What it tests |
|------|------|---------------|
| `ClaimServiceTest` | Unit (Mockito) | Business logic, fallback method, ArgumentCaptor |
| `ClaimControllerMvcTest` | @WebMvcTest + @MockBean | URL mapping, HTTP status, JSON response |
| `ClaimRepositoryTest` | @DataJpaTest | JPA save, findById, H2 integration |
| `FraudControllerMvcTest` | @WebMvcTest | Business rule via URL (FRAUD prefix) |
| `ClaimEventConsumerTest` | Pure JUnit | Consumer handles messages without error |
| `JwtAuthenticationFilterTest` | Unit + Reactor | Reactive filter: StepVerifier, MockServerWebExchange |

---

## Design Patterns Used

| Pattern | Where | Description |
|---------|-------|-------------|
| **API Gateway** | api-gateway | Single entry point for all clients |
| **Service Registry** | eureka-server | Dynamic service discovery |
| **Circuit Breaker** | claim-service | Fail-fast, prevent cascading failures |
| **Saga (Choreography)** | Kafka flow | Distributed transaction via events, no central coordinator |
| **Strangler Fig** | (conceptual) | Gradually replace monolith endpoints with microservices |
| **Sidecar** | (conceptual) | Config, logging agents deployed alongside service pods |
| **CQRS** | (partial) | Separate read path (GET + @Cacheable) from write path (POST) |

---

## Common Interview Questions Quick Reference

**Q: How do microservices communicate?**
> Synchronously: REST (Feign/RestTemplate/WebClient) or gRPC
> Asynchronously: Message brokers (Kafka, RabbitMQ, SQS)
> Choose sync when you need an immediate response (fraud pre-check).
> Choose async when the caller doesn't need to wait (background analysis).

**Q: How do you handle distributed transactions in microservices?**
> SAGA pattern: each service does its local transaction and publishes an event.
> If a step fails, compensating transactions (rollback events) are triggered.
> Types: Choreography (services react to events) vs Orchestration (central coordinator).

**Q: What is the difference between @Component, @Service, @Repository?**
> All three are `@Component` specializations — Spring scans and registers them as beans.
> `@Service` = business logic layer (semantic only in Spring)
> `@Repository` = data access layer (also enables exception translation)
> `@Controller` = web layer (handles HTTP)

**Q: What is Spring Boot auto-configuration?**
> Based on jars on the classpath + conditions (`@ConditionalOnClass`, `@ConditionalOnProperty`),
> Spring Boot auto-wires beans for you. Example: if `h2.jar` is on classpath,
> Spring auto-configures an H2 DataSource. You can override with your own `@Bean`.

**Q: What is the difference between @Mock and @MockBean?**
> `@Mock` (Mockito) = creates a mock — only works with `@ExtendWith(MockitoExtension.class)`, no Spring context.
> `@MockBean` (Spring) = creates a mock AND registers it as a Spring Bean in the application context.
> Use `@MockBean` in `@WebMvcTest` or `@SpringBootTest`. Use `@Mock` in pure unit tests.

**Q: What is Resilience4j's BulkHead pattern?**
> Limits concurrent calls to a downstream service (like a ship's bulkhead preventing flooding
> of the whole ship). If 10 concurrent calls are the limit, the 11th fails immediately
> instead of queuing and consuming resources.

---

## Project Structure

```
spring-cloud-app/
├── pom.xml                                  ← Parent: version management
├── docker-compose.yml                       ← Kafka + Zookeeper + Redis
│
├── config-server/                           ── PHASE 1 ──
│   └── src/main/resources/
│       ├── application.yml                  ← native profile, classpath config-repo
│       └── config-repo/application.yml      ← SHARED CONFIG for all services
│
├── eureka-server/                           ── PHASE 1 ──
│   └── EurekaServerApplication.java         ← @EnableEurekaServer
│
├── api-gateway/                             ── PHASE 2 ──
│   └── filter/JwtAuthenticationFilter.java  ← GlobalFilter, validates JWT
│
├── fraud-service/                           ── PHASE 3 + 5 ──
│   ├── controller/FraudController.java      ← GET /fraud/pre-check/{policyNumber}
│   └── kafka/ClaimEventConsumer.java        ← @KafkaListener, async deep analysis
│
└── claim-service/                           ── PHASE 3 + 4 + 5 ──
    ├── model/Claim.java                     ← @Entity (H2)
    ├── repository/ClaimRepository.java      ← extends JpaRepository
    ├── client/FraudServiceClient.java       ← @FeignClient(name="FRAUD-SERVICE")
    ├── service/ClaimService.java            ← @CircuitBreaker + @Retry + @Cacheable
    ├── controller/ClaimController.java      ← POST + GET endpoints
    └── kafka/ClaimKafkaProducer.java        ← KafkaTemplate publisher
```
