package br.com.ecommerce.backend.security;

import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import java.util.Base64;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SecretsGuardTest {

    private static final String STRONG_JWT = Base64.getEncoder().encodeToString(
            "Zk9mQ0x2M1BqX3J6dTJxWWc4bk5LYVRlb0hpV3NEcEU".getBytes());
    private static final String STRONG_LINK = "q8Zr3mT0vKd7YpL2sXc9WbN5hJf1AeGu";
    private static final String DEV_JWT = Base64.getEncoder().encodeToString(
            "dev-only-jwt-secret-never-use-it-in-production-0123456789".getBytes());

    private static List<String> prod(String jwt, String link, String admin, String db) {
        return SecretsGuard.problems(true, jwt, link, admin, db);
    }

    @Test
    void aStrongConfigurationHasNoProblems() {
        assertThat(prod(STRONG_JWT, STRONG_LINK, "a-long-admin-passphrase", "Hk3-real-db-secret")).isEmpty();
    }

    @Test
    void theDevelopmentValuesAreRefusedInProduction() {
        List<String> problems = prod(DEV_JWT, "dev-only-order-link-secret-change-me-0123456789", "admin12345", "ecommerce");

        assertThat(problems).hasSize(4);
        assertThat(String.join(" ", problems)).contains("JWT_SECRET", "ORDER_LINK_SECRET", "ADMIN_PASSWORD", "DATABASE_PASSWORD");
    }

    @Test
    void weakValuesAreRefusedInProduction() {
        assertThat(prod(STRONG_JWT, "too-short", "a-long-admin-passphrase", "Hk3-real-db-secret"))
                .anyMatch(p -> p.contains("ORDER_LINK_SECRET"));
        assertThat(prod(STRONG_JWT, STRONG_LINK, "short1", "Hk3-real-db-secret"))
                .anyMatch(p -> p.contains("ADMIN_PASSWORD"));
        assertThat(prod(STRONG_JWT, STRONG_LINK, "a-long-admin-passphrase", ""))
                .anyMatch(p -> p.contains("DATABASE_PASSWORD"));
    }

    @Test
    void theJwtKeyMustBeBase64OfAtLeast32Bytes() {
        for (String bad : new String[]{"", "not base64 !!", Base64.getEncoder().encodeToString("only-16-bytes!!".getBytes())}) {
            assertThat(SecretsGuard.problems(false, bad, STRONG_LINK, "x", "x")).as("'%s'", bad)
                    .anyMatch(p -> p.contains("JWT_SECRET"));
        }
    }

    @Test
    void developmentValuesAreFineOutsideProduction() {
        assertThat(SecretsGuard.problems(false, DEV_JWT, "dev-only-order-link-secret-change-me-0123456789",
                "admin12345", "ecommerce")).isEmpty();
    }

    private static SecretsGuard guardFor(MockEnvironment env) {
        SecretsGuard guard = new SecretsGuard();
        guard.setEnvironment(env);
        return guard;
    }

    private static MockEnvironment developmentValues() {
        return new MockEnvironment()
                .withProperty("jwt.secret", DEV_JWT)
                .withProperty("app.guest.order-link-secret", "dev-only-order-link-secret-change-me-0123456789")
                .withProperty("app.admin.password", "admin12345")
                .withProperty("spring.datasource.password", "ecommerce");
    }

    @Test
    void theGuardStopsStartupInProductionAndOnlyWarnsInDevelopment() {
        MockEnvironment production = developmentValues();
        production.setActiveProfiles("prod");

        assertThatThrownBy(() -> guardFor(production).postProcessBeanFactory(null))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("Refusing to start");
        assertThatCode(() -> guardFor(developmentValues()).postProcessBeanFactory(null)).doesNotThrowAnyException();
    }

    @Test
    void aStrongProductionEnvironmentStarts() {
        MockEnvironment production = new MockEnvironment()
                .withProperty("jwt.secret", STRONG_JWT)
                .withProperty("app.guest.order-link-secret", STRONG_LINK)
                .withProperty("app.admin.password", "a-long-admin-passphrase")
                .withProperty("spring.datasource.password", "Hk3-real-db-secret");
        production.setActiveProfiles("prod");

        assertThatCode(() -> guardFor(production).postProcessBeanFactory(null)).doesNotThrowAnyException();
    }
}
