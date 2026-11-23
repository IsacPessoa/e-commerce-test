package br.com.ecommerce.backend.it;

import br.com.ecommerce.backend.it.Api.Auth;
import br.com.ecommerce.backend.it.Api.Res;
import br.com.ecommerce.backend.it.Fixtures.Customer;
import br.com.ecommerce.backend.it.Fixtures.Item;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;

import static br.com.ecommerce.backend.it.Api.map;
import static org.assertj.core.api.Assertions.assertThat;

class CouponAdminIT extends AbstractIT {

    private static final String URL = "/api/admin/coupons";

    private Res create(Object body) {
        return api().post(URL, fixtures().admin(), body);
    }

    private static String code() {
        return "CP" + uid().toUpperCase();
    }

    private static String at(long days) {
        return LocalDateTime.now().plusDays(days).withNano(0).toString();
    }

    @Test
    void theCodeIsNormalizedAndMustBeUnique() {
        String code = code();

        Res created = create(map("code", "  " + code.toLowerCase() + " ", "discountType", "FIXED", "discountValue", 15));

        assertThat(created.status()).isEqualTo(201);
        assertThat(created.<String>at("$.code")).isEqualTo(code);
        assertThat(created.<String>at("$.status")).isEqualTo("ACTIVE");
        assertThat(created.<Integer>at("$.usedCount")).isZero();
        assertThat(create(map("code", code.toLowerCase(), "discountType", "FIXED", "discountValue", 1)).status())
                .as("same code in another case").isEqualTo(409);
    }

    @Test
    void invalidCouponsAreRefused() {
        for (Object body : List.<Object>of(
                map("code", "ab", "discountType", "FIXED", "discountValue", 5),
                map("code", "TEM ESPACO", "discountType", "FIXED", "discountValue", 5),
                map("code", "ÇÃO-" + uid(), "discountType", "FIXED", "discountValue", 5),
                map("code", code(), "discountType", "PERCENTAGE", "discountValue", 101),
                map("code", code(), "discountType", "FIXED", "discountValue", 0),
                map("code", code(), "discountType", "FIXED", "discountValue", -5),
                map("code", code(), "discountType", "FIXED", "discountValue", 1.999),
                map("code", code(), "discountType", "FIXED", "discountValue", 999999999),
                map("code", code(), "discountType", "BOGUS", "discountValue", 5),
                map("code", code(), "discountType", "FIXED", "discountValue", 5, "minOrderValue", -1),
                map("code", code(), "discountType", "FIXED", "discountValue", 5, "maxUses", -1),
                map("code", code(), "discountType", "FIXED", "discountValue", 5, "startsAt", at(5), "expiresAt", at(2)))) {
            assertThat(create(body).status()).as("%s", body).isEqualTo(400);
        }
    }

    @Test
    void theStatusReflectsTheWindowTheLimitAndTheSwitch() {
        Res scheduled = create(map("code", code(), "discountType", "FIXED", "discountValue", 5, "startsAt", at(2)));
        Res exhausted = create(map("code", code(), "discountType", "FIXED", "discountValue", 5, "maxUses", 0));
        Res open = create(map("code", code(), "discountType", "FIXED", "discountValue", 5));
        Res expired = create(map("code", code(), "discountType", "FIXED", "discountValue", 5, "expiresAt", at(1)));
        jdbc.update("update coupons set expires_at = ? where id = ?", LocalDateTime.now().minusMinutes(1),
                ((Number) expired.at("$.id")).longValue());

        assertThat(scheduled.<String>at("$.status")).isEqualTo("SCHEDULED");
        assertThat(exhausted.<String>at("$.status")).isEqualTo("EXHAUSTED");
        assertThat(api().get(URL + "/" + ((Number) expired.at("$.id")).longValue(), fixtures().admin())
                .<String>at("$.status")).isEqualTo("EXPIRED");
        String id = String.valueOf(((Number) open.at("$.id")).longValue());
        assertThat(api().patch(URL + "/" + id + "/active", fixtures().admin(), map("active", false)).<String>at("$.status"))
                .isEqualTo("INACTIVE");
    }

    @Test
    void theCodeCannotBeChangedByAnEdit() {
        Res created = create(map("code", code(), "discountType", "FIXED", "discountValue", 5));
        long id = ((Number) created.at("$.id")).longValue();

        Res edited = api().put(URL + "/" + id, fixtures().admin(), map("code", "OUTRO", "discountType", "PERCENTAGE",
                "discountValue", 20, "minOrderValue", 100, "maxUses", 3));

        assertThat(edited.status()).isEqualTo(200);
        assertThat(edited.<String>at("$.code")).isEqualTo(created.<String>at("$.code"));
        assertThat(edited.<String>at("$.discountType")).isEqualTo("PERCENTAGE");
        assertThat(edited.<Integer>at("$.maxUses")).isEqualTo(3);
        assertThat(api().put(URL + "/" + id, fixtures().admin(), map("discountType", "PERCENTAGE", "discountValue", 150))
                .status()).isEqualTo(400);
        assertThat(api().put(URL + "/999999999", fixtures().admin(), map("discountType", "FIXED", "discountValue", 5))
                .status()).isEqualTo(404);
    }

    @Test
    void aCouponUsedByAnOrderCannotBeDeletedUntilTheOrderIsCanceled() {
        Item item = fixtures().product("100.00", 5);
        String code = code();
        long id = ((Number) create(map("code", code, "discountType", "PERCENTAGE", "discountValue", 10)).at("$.id")).longValue();
        Customer customer = fixtures().customer();
        long addressId = fixtures().address(customer.auth());
        fixtures().addToCart(customer.auth(), item, 1);
        api().post("/api/cart/coupon", customer.auth(), map("code", code));
        long orderId = ((Number) api().post("/api/orders", customer.auth(), map("addressId", addressId,
                "shippingMethod", "ECONOMICO", "payment", Fixtures.payment(Fixtures.APPROVED_CARD))).at("$.id")).longValue();

        assertThat(api().delete(URL + "/" + id, fixtures().admin()).status()).isEqualTo(409);
        assertThat(api().get(URL + "/" + id, fixtures().admin()).<Integer>at("$.usedCount")).isEqualTo(1);
        // Editing it meanwhile does not disturb the counter.
        api().put(URL + "/" + id, fixtures().admin(), map("discountType", "PERCENTAGE", "discountValue", 15));
        assertThat(fixtures().couponUses(code)).isEqualTo(1);

        api().post("/api/orders/" + orderId + "/cancel", customer.auth(), "");

        assertThat(fixtures().couponUses(code)).isZero();
        assertThat(api().delete(URL + "/" + id, fixtures().admin()).status()).isEqualTo(204);
        assertThat(api().get(URL + "/" + id, fixtures().admin()).status()).isEqualTo(404);
        assertThat(api().delete(URL + "/" + id, fixtures().admin()).status()).isEqualTo(404);
    }

    @Test
    void editingACouponWhileOrdersUseItNeverLosesAUse() throws Exception {
        Item item = fixtures().product("100.00", 30);
        String code = code();
        long id = ((Number) create(map("code", code, "discountType", "PERCENTAGE", "discountValue", 10)).at("$.id")).longValue();
        List<Callable<Res>> tasks = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            Customer customer = fixtures().customer();
            long addressId = fixtures().address(customer.auth());
            fixtures().addToCart(customer.auth(), item, 1);
            api().post("/api/cart/coupon", customer.auth(), map("code", code));
            tasks.add(() -> api().post("/api/orders", customer.auth(), map("addressId", addressId,
                    "shippingMethod", "ECONOMICO", "payment", Fixtures.payment(Fixtures.APPROVED_CARD))));
        }
        for (int i = 0; i < 5; i++) {
            int value = 10 + i;
            tasks.add(() -> api().put(URL + "/" + id, fixtures().admin(),
                    map("discountType", "PERCENTAGE", "discountValue", value)));
        }

        List<Res> results = Parallel.run(tasks);

        long orders = results.subList(0, 5).stream().filter(r -> r.status() == 201).count();
        assertThat(orders).isEqualTo(5);
        assertThat(results.subList(5, 10)).extracting(Res::status).containsOnly(200);
        assertThat(fixtures().couponUses(code)).as("admin edits never overwrite the use counter").isEqualTo(5);
    }

    @Test
    void onlyAdminsManageCoupons() {
        Customer customer = fixtures().customer();

        assertThat(api().get(URL, Auth.NONE).status()).isEqualTo(401);
        assertThat(api().get(URL, customer.auth()).status()).isEqualTo(403);
        assertThat(api().post(URL, customer.auth(), map("code", code(), "discountType", "FIXED", "discountValue", 5)).status())
                .isEqualTo(403);
        assertThat(api().delete(URL + "/1", customer.auth()).status()).isEqualTo(403);
    }
}
