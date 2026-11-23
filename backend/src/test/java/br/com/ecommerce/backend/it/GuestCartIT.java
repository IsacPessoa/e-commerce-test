package br.com.ecommerce.backend.it;

import br.com.ecommerce.backend.it.Api.Auth;
import br.com.ecommerce.backend.it.Api.Res;
import br.com.ecommerce.backend.it.Fixtures.Item;
import br.com.ecommerce.backend.security.GuestTokens;
import org.junit.jupiter.api.Test;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.concurrent.Callable;

import static br.com.ecommerce.backend.it.Api.map;
import static org.assertj.core.api.Assertions.assertThat;

class GuestCartIT extends AbstractIT {

    private static String newToken() {
        byte[] bytes = new byte[32];
        new SecureRandom().nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private int guestCarts() {
        return jdbc.queryForObject("select count(*) from carts where user_id is null", Integer.class);
    }

    @Test
    void readingACartNeverCreatesOne() {
        int before = guestCarts();

        Res res = api().get("/api/cart", Auth.guest(newToken()));

        assertThat(res.status()).isEqualTo(200);
        assertThat(res.<List<Object>>at("$.items")).isEmpty();
        assertThat(guestCarts()).isEqualTo(before);
        assertThat(api().get("/api/cart", Auth.NONE).status()).isEqualTo(200);
    }

    @Test
    void writingWithoutAValidTokenIsRefused() {
        Item item = fixtures().product("20.00", 5);

        assertThat(fixtures().addToCart(Auth.NONE, item, 1).status()).as("no token").isEqualTo(400);
        assertThat(fixtures().addToCart(Auth.guest("curto"), item, 1).status()).as("short token").isEqualTo(400);
        assertThat(fixtures().addToCart(Auth.guest("a".repeat(31) + "!"), item, 1).status()).as("bad char").isEqualTo(400);
        assertThat(api().get("/api/cart", Auth.guest("curto")).status()).isEqualTo(400);
    }

    @Test
    void onlyTheHashOfTheTokenIsStoredAndEachTokenSeesOnlyItsOwnCart() {
        Item item = fixtures().product("20.00", 5);
        String mine = newToken();
        String other = newToken();

        assertThat(fixtures().addToCart(Auth.guest(mine), item, 2).status()).isEqualTo(200);

        assertThat(jdbc.queryForObject("select count(*) from carts where guest_token_hash = ?", Integer.class, mine))
                .as("the raw token must not be in the database").isZero();
        assertThat(jdbc.queryForObject("select count(*) from carts where guest_token_hash = ?", Integer.class,
                GuestTokens.hash(mine))).isEqualTo(1);
        assertThat(api().get("/api/cart", Auth.guest(other)).<List<Object>>at("$.items")).isEmpty();
        Res mineCart = api().get("/api/cart", Auth.guest(mine));
        int itemId = mineCart.at("$.items[0].id");
        assertThat(api().patch("/api/cart/items/" + itemId, Auth.guest(other), map("quantity", 1)).status())
                .as("another token cannot touch the item").isEqualTo(404);
        assertThat(api().delete("/api/cart/items/" + itemId, Auth.guest(other)).status()).isEqualTo(404);
    }

    @Test
    void stockIsCheckedWhenAddingAndUpdating() {
        Item item = fixtures().product("20.00", 3);
        Auth guest = Auth.guest(newToken());

        assertThat(fixtures().addToCart(guest, item, 2).status()).isEqualTo(200);
        assertThat(fixtures().addToCart(guest, item, 2).status()).as("2 + 2 > 3").isEqualTo(409);
        assertThat(fixtures().addToCart(guest, item, 1).<Integer>at("$.items[0].quantity")).isEqualTo(3);
        int itemId = api().get("/api/cart", guest).at("$.items[0].id");
        assertThat(api().patch("/api/cart/items/" + itemId, guest, map("quantity", 4)).status()).isEqualTo(409);
        assertThat(api().patch("/api/cart/items/" + itemId, guest, map("quantity", 0)).status()).isEqualTo(400);
    }

    @Test
    void aGuestCartCannotHoldMoreThanThirtyDifferentItems() {
        Auth guest = Auth.guest(newToken());
        for (int i = 0; i < 30; i++) {
            assertThat(fixtures().addToCart(guest, fixtures().product("10.00", 1), 1).status()).isEqualTo(200);
        }

        assertThat(fixtures().addToCart(guest, fixtures().product("10.00", 1), 1).status()).isEqualTo(400);
    }

    @Test
    void mergingMovesTheItemsCapsToStockAndDeletesTheGuestCart() {
        Item plenty = fixtures().product("20.00", 10);
        Item scarce = fixtures().product("30.00", 3);
        Fixtures.Customer customer = fixtures().customer();
        String token = newToken();

        fixtures().addToCart(customer.auth(), scarce, 1);                    // the account already has 1
        fixtures().addToCart(Auth.guest(token), plenty, 4);
        fixtures().addToCart(Auth.guest(token), scarce, 3);                  // 1 + 3 > stock 3
        api().post("/api/cart/coupon", Auth.guest(token), map("code", "WELCOME10"));

        Res merged = api().post("/api/cart/merge", new Auth(customer.auth().bearer(), token), "");

        assertThat(merged.status()).isEqualTo(200);
        assertThat(merged.<Integer>first("$.items[?(@.sku=='" + plenty.sku() + "')].quantity")).isEqualTo(4);
        assertThat(merged.<Integer>first("$.items[?(@.sku=='" + scarce.sku() + "')].quantity"))
                .as("capped to the stock instead of failing").isEqualTo(3);
        assertThat(merged.<String>at("$.couponCode")).isEqualTo("WELCOME10");
        assertThat(api().get("/api/cart", Auth.guest(token)).<List<Object>>at("$.items")).isEmpty();
        assertThat(jdbc.queryForObject("select count(*) from carts where guest_token_hash = ?", Integer.class,
                GuestTokens.hash(token))).isZero();
    }

    @Test
    void mergingRequiresALoginAndAValidToken() {
        Fixtures.Customer customer = fixtures().customer();

        assertThat(api().post("/api/cart/merge", Auth.guest(newToken()), "").status()).isEqualTo(401);
        assertThat(api().post("/api/cart/merge", customer.auth(), "").status()).as("no token header").isEqualTo(400);
        assertThat(api().post("/api/cart/merge", new Auth(customer.auth().bearer(), "curto"), "").status())
                .isEqualTo(400);
        // A token that never had a cart is simply a no-op.
        assertThat(api().post("/api/cart/merge", new Auth(customer.auth().bearer(), newToken()), "").status())
                .isEqualTo(200);
    }

    @Test
    void aLoggedInUserIgnoresTheGuestToken() {
        Item item = fixtures().product("20.00", 5);
        Fixtures.Customer customer = fixtures().customer();
        String token = newToken();
        fixtures().addToCart(Auth.guest(token), item, 1);

        Res cart = api().get("/api/cart", new Auth(customer.auth().bearer(), token));

        assertThat(cart.<List<Object>>at("$.items")).as("the account's own (empty) cart").isEmpty();
    }

    // ---- the two races found by hand while building guest checkout --------------------------------------

    @Test
    void firstRequestsOfANewVisitorRacingEachOtherAllSucceed() throws Exception {
        Item a = fixtures().product("10.00", 5);
        Item b = fixtures().product("10.00", 5);
        Item c = fixtures().product("10.00", 5);

        for (int round = 0; round < 5; round++) {
            Auth guest = Auth.guest(newToken());
            List<Res> results = Parallel.run(List.of(
                    () -> fixtures().addToCart(guest, a, 1),
                    () -> fixtures().addToCart(guest, b, 1),
                    () -> fixtures().addToCart(guest, c, 1)));

            assertThat(results).extracting(Res::status).as("round %d", round).containsOnly(200);
            assertThat(api().get("/api/cart", guest).<List<Object>>at("$.items")).hasSize(3);
        }
    }

    @Test
    void anAccountsFirstReadsAndTwoMergesAtTheSameInstantNeverFail() throws Exception {
        Item item = fixtures().product("10.00", 10);

        for (int round = 0; round < 5; round++) {
            Fixtures.Customer customer = fixtures().customer();   // brand new: no cart row yet
            String token = newToken();
            fixtures().addToCart(Auth.guest(token), item, 3);
            Auth both = new Auth(customer.auth().bearer(), token);

            List<Callable<Res>> tasks = new ArrayList<>();
            for (int i = 0; i < 4; i++) {
                tasks.add(() -> api().get("/api/cart", both));
            }
            tasks.add(() -> api().post("/api/cart/merge", both, ""));
            tasks.add(() -> api().post("/api/cart/merge", both, ""));

            assertThat(Parallel.run(tasks)).extracting(Res::status).as("round %d", round).containsOnly(200);
            assertThat(jdbc.queryForObject("select count(*) from carts c join users u on u.id = c.user_id "
                    + "where u.email = ?", Integer.class, customer.email())).isEqualTo(1);
            assertThat(api().get("/api/cart", customer.auth()).<Integer>at("$.items[0].quantity"))
                    .as("merged exactly once").isEqualTo(3);
        }
    }
}
