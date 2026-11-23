package br.com.ecommerce.backend.it;

import br.com.ecommerce.backend.it.Api.Auth;
import br.com.ecommerce.backend.it.Api.Res;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static br.com.ecommerce.backend.it.Api.map;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class AuthIT extends AbstractIT {

    @Test
    void registerThenLoginGivesATokenForACustomer() {
        String email = "novo-" + uid() + "@teste.local";

        assertThat(api().post("/api/auth/register", Auth.NONE,
                map("name", "Fulana", "email", email, "password", Fixtures.PASSWORD)).status()).isEqualTo(201);

        Auth auth = fixtures().login(email, Fixtures.PASSWORD);
        Res me = api().get("/api/me", auth);

        assertThat(me.status()).isEqualTo(200);
        assertThat(me.<String>at("$.role")).isEqualTo("CUSTOMER");
        assertThat(me.<String>at("$.email")).isEqualTo(email);
    }

    @Test
    void passwordIsStoredHashedNeverInTheClear() {
        String email = "hash-" + uid() + "@teste.local";
        api().post("/api/auth/register", Auth.NONE, map("name", "X", "email", email, "password", Fixtures.PASSWORD));

        String stored = jdbc.queryForObject("select password_hash from users where email = ?", String.class, email);

        assertThat(stored).isNotEqualTo(Fixtures.PASSWORD).startsWith("$2");
    }

    @Test
    void rejectsADuplicateEmailAndInvalidData() {
        String email = "dup-" + uid() + "@teste.local";
        api().post("/api/auth/register", Auth.NONE, map("name", "A", "email", email, "password", Fixtures.PASSWORD));

        assertThat(api().post("/api/auth/register", Auth.NONE,
                map("name", "B", "email", email, "password", Fixtures.PASSWORD)).status()).isEqualTo(409);
        assertThat(api().post("/api/auth/register", Auth.NONE,
                map("name", "B", "email", "sem-arroba", "password", Fixtures.PASSWORD)).status()).isEqualTo(400);
        assertThat(api().post("/api/auth/register", Auth.NONE,
                map("name", "B", "email", "curta-" + uid() + "@teste.local", "password", "1234567")).status())
                .as("password shorter than 8 characters").isEqualTo(400);
        assertThat(api().post("/api/auth/register", Auth.NONE,
                map("name", "", "email", "vazio-" + uid() + "@teste.local", "password", Fixtures.PASSWORD)).status())
                .isEqualTo(400);
    }

    @Test
    void wrongPasswordAndUnknownEmailLookTheSame() {
        Fixtures.Customer customer = fixtures().customer();

        Res wrongPassword = api().post("/api/auth/login", Auth.NONE,
                map("email", customer.email(), "password", "outra-senha-qualquer"));
        Res unknownEmail = api().post("/api/auth/login", Auth.NONE,
                map("email", "ninguem-" + uid() + "@teste.local", "password", Fixtures.PASSWORD));

        assertThat(wrongPassword.status()).isEqualTo(401);
        assertThat(unknownEmail.status()).isEqualTo(401);
        // Same message: the response must not reveal which emails have an account.
        assertThat(wrongPassword.message()).isEqualTo(unknownEmail.message());
    }

    @Test
    void protectedEndpointsRefuseMissingGarbageAndTamperedTokens() {
        String valid = fixtures().customer().auth().bearer();
        String tampered = valid.substring(0, valid.length() - 3) + (valid.endsWith("abc") ? "xyz" : "abc");

        assertThat(api().get("/api/me", Auth.NONE).status()).isEqualTo(401);
        assertThat(api().get("/api/me", Auth.user("isto.nao.e.um.jwt")).status()).isEqualTo(401);
        assertThat(api().get("/api/me", Auth.user(tampered)).status()).isEqualTo(401);
        assertThat(api().get("/api/orders", Auth.NONE).status()).isEqualTo(401);
        assertThat(api().get("/api/addresses", Auth.NONE).status()).isEqualTo(401);
    }

    @Test
    void resetPasswordFlowWorksOnceAndInvalidatesTheOldPassword() {
        Fixtures.Customer customer = fixtures().customer();

        assertThat(api().post("/api/auth/forgot-password", Auth.NONE, map("email", customer.email())).status())
                .isEqualTo(200);
        ArgumentCaptor<String> token = ArgumentCaptor.forClass(String.class);
        verify(emailService).sendPasswordResetEmail(eq(customer.email()), token.capture());

        assertThat(api().post("/api/auth/reset-password", Auth.NONE,
                map("token", token.getValue(), "newPassword", "nova-senha-123")).status()).isEqualTo(200);

        assertThat(api().post("/api/auth/login", Auth.NONE,
                map("email", customer.email(), "password", Fixtures.PASSWORD)).status()).isEqualTo(401);
        assertThat(api().post("/api/auth/login", Auth.NONE,
                map("email", customer.email(), "password", "nova-senha-123")).status()).isEqualTo(200);
        // A reset link works only once.
        assertThat(api().post("/api/auth/reset-password", Auth.NONE,
                map("token", token.getValue(), "newPassword", "outra-senha-456")).status()).isEqualTo(400);
    }

    @Test
    void forgotPasswordForAnUnknownEmailLooksSuccessfulButSendsNothing() {
        String unknown = "fantasma-" + uid() + "@teste.local";

        assertThat(api().post("/api/auth/forgot-password", Auth.NONE, map("email", unknown)).status()).isEqualTo(200);

        verify(emailService, never()).sendPasswordResetEmail(eq(unknown), org.mockito.ArgumentMatchers.anyString());
    }

    @Test
    void resetWithABogusTokenIsRefused() {
        assertThat(api().post("/api/auth/reset-password", Auth.NONE,
                map("token", "nao-existe", "newPassword", "qualquer-senha-123")).status()).isEqualTo(400);
        assertThat(api().post("/api/auth/reset-password", Auth.NONE,
                map("token", "x", "newPassword", "curta")).status()).isEqualTo(400);
    }
}
