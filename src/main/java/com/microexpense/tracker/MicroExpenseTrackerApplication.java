package com.microexpense.tracker;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Spring Boot entry point.
 * Uses PostgreSQL + Flyway + JPA by default ({@code tracker.storage.mode=jpa}),
 * or local CSV storage when started with {@code --spring.profiles.active=csv}.
 */
@SpringBootApplication
public class MicroExpenseTrackerApplication {

    public static void main(String[] args) {
        SpringApplication.run(MicroExpenseTrackerApplication.class, args);
    }
}
