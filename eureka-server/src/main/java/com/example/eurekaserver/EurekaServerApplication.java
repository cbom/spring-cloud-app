package com.example.eurekaserver;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.netflix.eureka.server.EnableEurekaServer;

/**
 * PHASE 1 — Eureka Server (Service Registry)
 * ============================================
 * INTERVIEW CONCEPT: Service Discovery / Service Registry Pattern
 *
 * Problem Without This:
 *   - Claim-Service wants to call Fraud-Service.
 *   - Fraud-Service IP and port could change (scaling, restarts, cloud deployments).
 *   - Hardcoding "http://localhost:8082" breaks when you run 2 instances of Fraud-Service.
 *
 * Solution — Service Registry (Eureka):
 *   - Each service REGISTERS itself on startup: "Hi, I'm FRAUD-SERVICE at 192.168.1.5:8082"
 *   - Caller (Claim-Service) DISCOVERS: "Where is FRAUD-SERVICE?" → Eureka returns the address
 *   - This is called Client-Side Load Balancing: the caller asks the registry, then picks an instance
 *
 * @EnableEurekaServer — ONE annotation. This starts the Eureka dashboard + REST API.
 *
 * VERIFY: Open http://localhost:8761 after starting this service.
 * You'll see the Eureka dashboard. After starting other services, you'll
 * see them appear in the "Instances currently registered with Eureka" table.
 */
@SpringBootApplication
@EnableEurekaServer
public class EurekaServerApplication {
    public static void main(String[] args) {
        SpringApplication.run(EurekaServerApplication.class, args);
    }
}
