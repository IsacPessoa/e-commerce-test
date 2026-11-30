package br.com.ecommerce.backend.it;

import br.com.ecommerce.backend.client.CepClient;
import br.com.ecommerce.backend.service.EmailService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;

/**
 * Base of every integration test: the whole application, against a real PostgreSQL (the same image as
 * docker-compose) that is started once and shared by all test classes. Flyway builds the schema from migration V1,
 * so these tests also prove that the migrations work on an empty database. The dev database is never touched.
 *
 * Skipped (not failed) when Docker is not available.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
public abstract class AbstractIT {

    /** Started lazily, on the first context load, and stopped with the JVM (Ryuk). */
    private static final class Database {
        static final PostgreSQLContainer CONTAINER = new PostgreSQLContainer("postgres:16");

        static {
            CONTAINER.start();
        }
    }

    private static final Path UPLOADS = newTempDir();

    private static Path newTempDir() {
        try {
            return Files.createTempDirectory("ecommerce-it-uploads");
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    @DynamicPropertySource
    static void properties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", () -> Database.CONTAINER.getJdbcUrl());
        registry.add("spring.datasource.username", () -> Database.CONTAINER.getUsername());
        registry.add("spring.datasource.password", () -> Database.CONTAINER.getPassword());
        registry.add("spring.jpa.show-sql", () -> "false");
        registry.add("app.storage.local-dir", UPLOADS::toString);
        // Tests create dozens of accounts and log in as the admin from one address; only RateLimitIT turns the limits on.
        registry.add("app.security.rate-limit.enabled", () -> "false");
        // The key the payment tests sign provider notifications with.
        registry.add("app.payment.stripe.webhook-secret", () -> "whsec_integration_tests");
    }

    /** Nothing leaves the machine: e-mails are captured here and ViaCEP is never called. */
    @MockitoBean
    protected EmailService emailService;

    @MockitoBean
    protected CepClient cepClient;

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected JdbcTemplate jdbc;

    private Api api;
    private Fixtures fixtures;

    protected Api api() {
        if (api == null) {
            api = new Api(mockMvc);
        }
        return api;
    }

    protected Fixtures fixtures() {
        if (fixtures == null) {
            fixtures = new Fixtures(api(), jdbc);
        }
        return fixtures;
    }

    /** Short unique text, so tests share one database without stepping on each other's data. */
    protected static String uid() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    protected static Path uploadsDir() {
        return UPLOADS;
    }
}
