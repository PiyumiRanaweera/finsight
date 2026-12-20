package com.piyumi.finsight_backend;

import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;

/**
 * Runs the real configuration, migrations included, against a disposable PostgreSQL.
 * AI is left unconfigured so tests never call Gemini.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "app.jwt.secret=test-only-secret-that-is-long-enough-for-hmac-sha256",
        "app.rate-limit.auth-per-minute=1000",
        "app.gemini.api-key="
})
public abstract class IntegrationTestBase {

    // Shared by all test classes, because Spring reuses one context (and its connections) for them.
    // Testcontainers removes it when the JVM exits.
    static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:16-alpine");

    static {
        postgres.start();
    }

    @DynamicPropertySource
    static void configureDatasource(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", postgres::getJdbcUrl);
        registry.add("spring.datasource.username", postgres::getUsername);
        registry.add("spring.datasource.password", postgres::getPassword);
    }
}
