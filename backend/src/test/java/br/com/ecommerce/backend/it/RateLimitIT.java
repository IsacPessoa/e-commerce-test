package br.com.ecommerce.backend.it;

import br.com.ecommerce.backend.it.Api.Auth;
import br.com.ecommerce.backend.it.Api.Res;
import br.com.ecommerce.backend.it.Fixtures.Customer;
import br.com.ecommerce.backend.it.Fixtures.Item;
import br.com.ecommerce.backend.security.RateLimitProperties;
import br.com.ecommerce.backend.security.RateLimiter;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.Duration;

import static br.com.ecommerce.backend.it.Api.map;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/**
 * Brute force and abuse protection, against the real endpoints. The limiter is switched on only here (the other tests
 * act as one address and would trip it) and emptied around each test.
 */
class RateLimitIT extends AbstractIT {

    @Autowired
    private RateLimitProperties properties;

    @Autowired
    private RateLimiter limiter;

    @BeforeEach
    void limitsOn() {
        limiter.clear();
        properties.setEnabled(true);
    }

    @AfterEach
    void limitsOff() {
        properties.setEnabled(false);
        properties.setForgotPasswordIp(new RateLimitProperties.Rule(5, Duration.ofHours(1)));
        limiter.clear();
    }

    private Res login(String email, String password) {
        return api().post("/api/auth/login", Auth.NONE, map("email", email, "password", password));
    }

    // ---- login ------------------------------------------------------------------------------------------

    @Test
    void afterFiveWrongPasswordsTheAccountIsLockedEvenForTheRightOne() {
        Customer customer = fixtures().customer();

        for (int i = 0; i < 5; i++) {
            assertThat(login(customer.email(), "wrong-" + i).status()).as("attempt %d", i + 1).isEqualTo(401);
        }

        Res locked = login(customer.email(), Fixtures.PASSWORD);
        assertThat(locked.status()).as("the right password is refused too while locked").isEqualTo(429);
        assertThat(locked.retryAfter()).isNotNull();
        assertThat(Long.parseLong(locked.retryAfter())).isBetween(1L, 15 * 60L);
        assertThat(locked.message()).contains("Too many attempts");
    }

    @Test
    void lockingOneAccountDoesNotLockAnotherFromTheSameAddress() {
        Customer attacked = fixtures().customer();
        Customer other = fixtures().customer();
        for (int i = 0; i < 5; i++) {
            login(attacked.email(), "wrong-" + i);
        }

        assertThat(login(attacked.email(), Fixtures.PASSWORD).status()).isEqualTo(429);
        assertThat(login(other.email(), Fixtures.PASSWORD).status()).isEqualTo(200);
    }

    @Test
    void aSuccessfulLoginClearsTheFailures() {
        Customer customer = fixtures().customer();

        for (int round = 0; round < 3; round++) {
            for (int i = 0; i < 4; i++) {
                assertThat(login(customer.email(), "wrong").status()).isEqualTo(401);
            }
            assertThat(login(customer.email(), Fixtures.PASSWORD).status())
                    .as("round %d: 4 typos then the right one, never locked", round).isEqualTo(200);
        }
    }

    @Test
    void successfulLoginsAreNeverCounted() {
        Customer customer = fixtures().customer();

        for (int i = 0; i < 12; i++) {
            assertThat(login(customer.email(), Fixtures.PASSWORD).status()).as("login %d", i + 1).isEqualTo(200);
        }
    }

    @Test
    void tryingManyAccountsFromOneAddressIsStopped() {
        // Password spraying: one wrong guess against many accounts never trips the per-account limit.
        int refusedAt = -1;
        for (int i = 0; i < 40 && refusedAt < 0; i++) {
            if (login("nobody-" + uid() + "@teste.local", "Spring2026!").status() == 429) {
                refusedAt = i + 1;
            }
        }

        assertThat(refusedAt).as("refused on the 31st failure from the address").isEqualTo(31);
    }

    @Test
    void anUnknownEmailGetsTheSameAnswerAsAWrongPassword() {
        Customer customer = fixtures().customer();

        Res wrongPassword = login(customer.email(), "wrong");
        Res unknown = login("nobody-" + uid() + "@teste.local", "wrong");

        assertThat(unknown.status()).isEqualTo(wrongPassword.status()).isEqualTo(401);
        assertThat(unknown.message()).isEqualTo(wrongPassword.message());
    }

    @Test
    void theAdminAccountIsProtectedToo() {
        for (int i = 0; i < 5; i++) {
            assertThat(login("admin@shop.local", "guess-" + i).status()).isEqualTo(401);
        }

        assertThat(login("admin@shop.local", "admin12345").status()).isEqualTo(429);
    }

    // ---- sign-up, password reset ------------------------------------------------------------------------

    @Test
    void registrationsFromOneAddressAreCapped() {
        int created = 0;
        Res last = null;
        for (int i = 0; i < 12; i++) {
            last = api().post("/api/auth/register", Auth.NONE, map("name", "Bot " + i,
                    "email", "bot-" + uid() + "@teste.local", "password", "senha-de-teste-123"));
            if (last.status() == 201) {
                created++;
            }
        }

        assertThat(created).isEqualTo(10);
        assertThat(last.status()).isEqualTo(429);
    }

    @Test
    void passwordResetMailsToOneInboxAreCappedAndTheAnswerNeverRevealsWhoHasAnAccount() {
        // The per-address cap is its own test; widen it so only the per-inbox cap is in play here.
        properties.setForgotPasswordIp(new RateLimitProperties.Rule(100, Duration.ofHours(1)));
        Customer customer = fixtures().customer();
        String ghost = "ghost-" + uid() + "@teste.local";

        for (int i = 0; i < 3; i++) {
            assertThat(api().post("/api/auth/forgot-password", Auth.NONE, map("email", customer.email())).status()).isEqualTo(200);
            assertThat(api().post("/api/auth/forgot-password", Auth.NONE, map("email", ghost)).status()).isEqualTo(200);
        }

        assertThat(api().post("/api/auth/forgot-password", Auth.NONE, map("email", customer.email())).status())
                .as("4th request for a real account").isEqualTo(429);
        assertThat(api().post("/api/auth/forgot-password", Auth.NONE, map("email", ghost)).status())
                .as("4th for an address that has no account: same answer, nothing to learn").isEqualTo(429);
    }

    @Test
    void passwordResetRequestsFromOneAddressAreCapped() {
        int accepted = 0;
        for (int i = 0; i < 8; i++) {
            if (api().post("/api/auth/forgot-password", Auth.NONE, map("email", "p-" + uid() + "@teste.local")).status() == 200) {
                accepted++;
            }
        }

        assertThat(accepted).isEqualTo(5);
    }

    @Test
    void theCapOnOneInboxIgnoresLetterCase() {
        String email = "Mixed.Case-" + uid() + "@Teste.Local";
        for (int i = 0; i < 3; i++) {
            api().post("/api/auth/forgot-password", Auth.NONE, map("email", i % 2 == 0 ? email : email.toLowerCase()));
        }

        assertThat(api().post("/api/auth/forgot-password", Auth.NONE, map("email", email.toUpperCase())).status()).isEqualTo(429);
    }

    // ---- guest checkout ---------------------------------------------------------------------------------

    private Res guestPix(String cartToken, String email, Item item) {
        fixtures().addToCart(Auth.guest(cartToken), item, 1);
        return api().post("/api/orders", Auth.guest(cartToken), map(
                "address", Fixtures.addressBody("SP"), "guest", map("name", "Visitante", "email", email),
                "shippingMethod", "ECONOMICO", "payment", map("method", "PIX")));
    }

    @Test
    void oneAddressCannotUseTheShopToFillAStrangersInbox() {
        Item item = fixtures().product("50.00", 40);
        String victim = "victim-" + uid() + "@teste.local";

        for (int i = 0; i < 5; i++) {
            assertThat(guestPix("cart-" + uid() + "-token-0123456789abcdef-" + i, victim, item).status())
                    .as("order %d", i + 1).isEqualTo(201);
        }

        Res refused = guestPix("cart-" + uid() + "-token-0123456789abcdef-x", victim, item);
        assertThat(refused.status()).isEqualTo(429);
        assertThat(guestPix("cart-" + uid() + "-token-0123456789abcdef-y", "someone-else-" + uid() + "@teste.local", item)
                .status()).as("other recipients are unaffected").isEqualTo(201);
    }

    @Test
    void aRefusedGuestOrderReservesNothing() {
        Item item = fixtures().product("50.00", 10);
        String victim = "victim-" + uid() + "@teste.local";
        for (int i = 0; i < 5; i++) {
            guestPix("cart-" + uid() + "-token-0123456789abcdef-" + i, victim, item);
        }
        int stockBefore = fixtures().stock(item);

        assertThat(guestPix("cart-" + uid() + "-token-0123456789abcdef-z", victim, item).status()).isEqualTo(429);

        assertThat(fixtures().stock(item)).isEqualTo(stockBefore);
    }

    @Test
    void customersWithAnAccountAreNotSubjectToTheGuestOrderLimit() {
        Item item = fixtures().product("50.00", 40);
        Customer customer = fixtures().customer();
        long address = fixtures().address(customer.auth());

        for (int i = 0; i < 6; i++) {
            fixtures().addToCart(customer.auth(), item, 1);
            Res placed = api().post("/api/orders", customer.auth(), map("addressId", address, "shippingMethod", "ECONOMICO",
                    "payment", Fixtures.payment(Fixtures.APPROVED_CARD)));
            assertThat(placed.status()).as("order %d", i + 1).isEqualTo(201);
        }
    }

    @Test
    void oneAddressCannotCreateCartsWithoutEnd() {
        Item item = fixtures().product("50.00", 5);

        int accepted = 0;
        for (int i = 0; i < 105; i++) {
            if (fixtures().addToCart(Auth.guest("flood-" + uid() + "-token-0123456789abcdef"), item, 1).status() == 200) {
                accepted++;
            }
        }

        assertThat(accepted).isEqualTo(100);
    }

    // ---- switch ---------------------------------------------------------------------------------------

    @Test
    void theLimitsCanBeSwitchedOffForLocalExperiments() {
        properties.setEnabled(false);
        Customer customer = fixtures().customer();

        for (int i = 0; i < 12; i++) {
            assertThat(login(customer.email(), "wrong").status()).isEqualTo(401);
        }
        assertThat(login(customer.email(), Fixtures.PASSWORD).status()).isEqualTo(200);
        verify(emailService, never()).send(anyString(), anyString(), anyString());
    }
}
