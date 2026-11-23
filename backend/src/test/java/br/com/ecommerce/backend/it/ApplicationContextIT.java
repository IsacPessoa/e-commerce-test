package br.com.ecommerce.backend.it;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ApplicationContextIT extends AbstractIT {

    @Test
    void everyMigrationAppliesOnAnEmptyDatabase() {
        Integer applied = jdbc.queryForObject(
                "select count(*) from flyway_schema_history where success = true", Integer.class);
        Integer failed = jdbc.queryForObject(
                "select count(*) from flyway_schema_history where success = false", Integer.class);

        assertThat(applied).isGreaterThanOrEqualTo(13);
        assertThat(failed).isZero();
    }

    @Test
    void seedsTheAdministratorAndTheSampleCoupons() {
        assertThat(jdbc.queryForObject("select role from users where email = 'admin@shop.local'", String.class))
                .isEqualTo("ADMIN");
        assertThat(jdbc.queryForList("select code from coupons order by code", String.class))
                .contains("WELCOME10", "MENOS20", "EXPIRADO", "ESGOTADO");
    }

    @Test
    void theAdministratorCanLogIn() {
        Api.Res login = api().post("/api/auth/login", Api.Auth.NONE,
                Api.map("email", "admin@shop.local", "password", "admin12345"));

        assertThat(login.status()).isEqualTo(200);
        assertThat(login.<String>at("$.token")).isNotBlank();
    }
}
