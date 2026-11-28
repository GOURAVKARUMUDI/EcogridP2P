package com.ecogrid.config;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.config.server.EnableConfigServer;

/**
 * EcoGrid Centralized Configuration Server (Spring Cloud Config).
 *
 * Serves version-controlled, non-sensitive shared and service-specific
 * configuration across dev, test, docker, and cloud profiles on port 8888.
 * Starts independently before Eureka and all business services to avoid
 * circular startup dependencies.
 */
@SpringBootApplication
@EnableConfigServer
public class ConfigServerApplication {

    public static void main(String[] args) {
        SpringApplication.run(ConfigServerApplication.class, args);
    }
}
