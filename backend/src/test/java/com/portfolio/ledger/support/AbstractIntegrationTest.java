package com.portfolio.ledger.support;

import org.junit.jupiter.api.Tag;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/** Base class for tests that need a real PostgreSQL instance via Testcontainers. */
@Tag("integration")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public abstract class AbstractIntegrationTest {

    // Singleton container: started once per JVM and deliberately never stopped.
    // With @Testcontainers/@Container, JUnit stops the container after each test
    // class, but Spring caches and reuses the application context across classes —
    // so the second class onwards would inherit a datasource pointing at a dead
    // container's port. Ryuk reaps this container when the JVM exits.
    // Every test seeds its own data with fresh UUIDs, so sharing one database
    // across the IT classes causes no interference.
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>(DockerImageName.parse("postgres:16-alpine"))
            .withDatabaseName("ledger")
            .withUsername("ledger")
            .withPassword("ledger");

    static {
        POSTGRES.start();
    }

    @DynamicPropertySource
    static void registerDataSourceProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }
}
