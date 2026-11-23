package br.com.ecommerce.backend.it;

import br.com.ecommerce.backend.it.Api.Auth;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

class AdminAccessIT extends AbstractIT {

    @ParameterizedTest
    @ValueSource(strings = {
            "/api/admin/products", "/api/admin/orders", "/api/admin/coupons", "/api/admin/promotions",
            "/api/admin/dashboard"})
    void adminAreaIsClosedToVisitorsAndCustomersAndOpenToAdmins(String path) {
        Auth customer = fixtures().customer().auth();

        assertThat(api().get(path, Auth.NONE).status()).as("visitor on %s", path).isEqualTo(401);
        assertThat(api().get(path, customer).status()).as("customer on %s", path).isEqualTo(403);
        assertThat(api().get(path, fixtures().admin()).status()).as("admin on %s", path).isEqualTo(200);
    }

    @Test
    void aCustomerCannotWriteToTheAdminAreaEither() {
        Auth customer = fixtures().customer().auth();

        assertThat(api().post("/api/admin/products", customer, "{}").status()).isEqualTo(403);
        assertThat(api().post("/api/admin/coupons", customer, "{}").status()).isEqualTo(403);
        assertThat(api().post("/api/admin/promotions", customer, "{}").status()).isEqualTo(403);
        assertThat(api().post("/api/admin/orders/1/status", customer, "{}").status()).isEqualTo(403);
        assertThat(api().put("/api/admin/orders/1/tracking", customer, "{}").status()).isEqualTo(403);
        assertThat(api().delete("/api/admin/coupons/1", customer).status()).isEqualTo(403);
    }

    @Test
    void theRoleIsReadFromTheDatabaseOnEveryRequest() {
        Fixtures.Customer customer = fixtures().customer();
        assertThat(api().get("/api/admin/products", customer.auth()).status()).isEqualTo(403);

        jdbc.update("update users set role = 'ADMIN' where email = ?", customer.email());
        // Same token, no new login: promotion applies immediately...
        assertThat(api().get("/api/admin/products", customer.auth()).status()).isEqualTo(200);
        assertThat(api().get("/api/me", customer.auth()).<String>at("$.role")).isEqualTo("ADMIN");

        jdbc.update("update users set role = 'CUSTOMER' where email = ?", customer.email());
        // ...and so does demotion: a stolen admin token stops working as soon as the role is removed.
        assertThat(api().get("/api/admin/products", customer.auth()).status()).isEqualTo(403);
    }
}
