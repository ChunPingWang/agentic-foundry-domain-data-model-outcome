package com.example.sales;

import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;

/**
 * Shared PostgreSQL Testcontainer using the singleton-container pattern.
 *
 * We intentionally do NOT use @Testcontainers / @Container here. That JUnit
 * extension ties the container lifecycle to a single test class and STOPS the
 * static container once the first test class finishes. Because the same static
 * container instance is shared across every subclass, the next test class then
 * tries to connect to an already-stopped container, producing
 * "CannotCreateTransaction: Could not open JPA EntityManager for transaction".
 *
 * The singleton pattern below starts the container exactly once for the whole
 * JVM and lets the JVM shutdown reap it (Ryuk/Testcontainers handles removal),
 * so it stays available for all test classes.
 */
public abstract class AbstractPostgresTest {

    static final PostgreSQLContainer<?> POSTGRES;

    static {
        POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
                .withDatabaseName("sales")
                .withUsername("sales")
                .withPassword("sales");
        POSTGRES.start();
    }

    @DynamicPropertySource
    static void datasourceProps(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "update");
    }
}