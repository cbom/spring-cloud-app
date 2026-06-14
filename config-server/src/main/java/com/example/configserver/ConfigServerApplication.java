package com.example.configserver;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.config.server.EnableConfigServer;

/**
 * PHASE 1 — Config Server
 * ========================
 * INTERVIEW CONCEPT: Centralized Configuration
 *
 * Problem Without This:
 *   - 5 services, each with their own application.yml
 *   - Changing "kafka broker address" means updating 5 files and redeploying 5 services
 *
 * Solution — Config Server:
 *   - ONE place (config-repo/application.yml) holds shared config
 *   - All services fetch their config from THIS server on startup
 *   - To change broker address: update 1 file, optionally refresh all services via /actuator/refresh
 *
 * @EnableConfigServer — That's it. This ONE annotation activates the entire Config Server.
 * Spring Boot auto-configures the HTTP endpoints that serve config files.
 */
@SpringBootApplication
@EnableConfigServer
public class ConfigServerApplication {
    public static void main(String[] args) {
        SpringApplication.run(ConfigServerApplication.class, args);
    }
}
