package br.com.ecommerce.backend.it;

import br.com.ecommerce.backend.it.Api.Auth;
import br.com.ecommerce.backend.it.Api.Res;
import br.com.ecommerce.backend.it.Fixtures.Customer;
import br.com.ecommerce.backend.it.Fixtures.Item;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static br.com.ecommerce.backend.it.Api.map;
import static org.assertj.core.api.Assertions.assertThat;

class PromotionsIT extends AbstractIT {

    private static String in(long days) {
        return LocalDateTime.now().plusDays(days).withNano(0).toString();
    }

    private Map<String, Object> promo(String name, Object percent, String startsAt, String endsAt, String category,
                                      Item... items) {
        return map("name", name, "discountPercent", percent, "startsAt", startsAt, "endsAt", endsAt,
                "category", category, "productIds", java.util.Arrays.stream(items).map(Item::productId).toList());
    }

    private long createPromo(Map<String, Object> body) {
        Res res = api().post("/api/admin/promotions", fixtures().admin(), body);
        assertThat(res.status()).as(res.body()).isEqualTo(201);
        return ((Number) res.at("$.id")).longValue();
    }

    private BigDecimal salePrice(Item item) {
        return api().get("/api/products/" + item.productId(), Auth.NONE).money("$.variations[0].salePrice");
    }

    private String promotionName(Item item) {
        return api().get("/api/products/" + item.productId(), Auth.NONE).at("$.promotion.name");
    }

    private void endNow(long promotionId) {
        // Simulates the end date arriving: the price is computed live, so nothing else has to happen.
        jdbc.update("update promotions set ends_at = ? where id = ?", LocalDateTime.now().minusMinutes(1), promotionId);
    }

    @Test
    void aProductPromotionShowsTheSalePriceAndLeavesTheListPriceAlone() {
        Item item = fixtures().product("100.00", 5);
        Item other = fixtures().product("100.00", 5);

        createPromo(promo("Promo " + uid(), 20, null, in(2), null, item));

        Res product = api().get("/api/products/" + item.productId(), Auth.NONE);
        assertThat(product.money("$.variations[0].salePrice")).isEqualByComparingTo("80.00");
        assertThat(product.money("$.variations[0].price")).isEqualByComparingTo("100.00");
        assertThat(product.money("$.promotion.discountPercent")).isEqualByComparingTo("20");
        assertThat(salePrice(other)).as("an unrelated product").isNull();
        assertThat(api().get("/api/products", Auth.NONE).<List<String>>at("$[?(@.id==" + item.productId() + ")].promotion.name"))
                .hasSize(1);
    }

    @Test
    void aCategoryPromotionCoversEveryProductOfTheCategoryIgnoringCase() {
        String category = "Cat-" + uid();
        Item inside = fixtures().product(category, "59.90", 5);
        Item outside = fixtures().product("59.90", 5);

        createPromo(promo("Cat " + uid(), 10, null, null, category.toLowerCase(), new Item[0]));

        assertThat(salePrice(inside)).isEqualByComparingTo("53.91");
        assertThat(salePrice(outside)).isNull();
    }

    @Test
    void whenSeveralPromotionsCoverAProductTheBiggestWinsAndTheyDoNotStack() {
        Item item = fixtures().product("100.00", 5);
        createPromo(promo("Pequena " + uid(), 10, null, null, null, item));
        long big = createPromo(promo("Grande " + uid(), 25, null, null, null, item));
        createPromo(promo("Media " + uid(), 15, null, null, null, item));

        assertThat(salePrice(item)).isEqualByComparingTo("75.00");
        assertThat(promotionName(item)).startsWith("Grande");

        api().patch("/api/admin/promotions/" + big + "/active", fixtures().admin(), map("active", false));
        assertThat(salePrice(item)).as("next best").isEqualByComparingTo("85.00");
    }

    @Test
    void scheduledDeactivatedAndEndedPromotionsDoNotApply() {
        Item item = fixtures().product("100.00", 5);
        long scheduled = createPromo(promo("Agendada " + uid(), 50, in(1), in(3), null, item));
        assertThat(api().get("/api/admin/promotions/" + scheduled, fixtures().admin()).<String>at("$.status"))
                .isEqualTo("SCHEDULED");
        assertThat(salePrice(item)).isNull();

        long running = createPromo(promo("No ar " + uid(), 20, null, in(2), null, item));
        assertThat(salePrice(item)).isEqualByComparingTo("80.00");

        api().patch("/api/admin/promotions/" + running + "/active", fixtures().admin(), map("active", false));
        assertThat(salePrice(item)).isNull();
        api().patch("/api/admin/promotions/" + running + "/active", fixtures().admin(), map("active", true));
        assertThat(salePrice(item)).isEqualByComparingTo("80.00");

        endNow(running);
        assertThat(salePrice(item)).as("past its end").isNull();
        assertThat(api().get("/api/admin/promotions/" + running, fixtures().admin()).<String>at("$.status"))
                .isEqualTo("ENDED");
    }

    @Test
    void invalidPromotionsAreRefused() {
        Item item = fixtures().product("100.00", 5);
        Auth admin = fixtures().admin();
        String url = "/api/admin/promotions";

        assertThat(api().post(url, admin, promo("Sem escopo", 10, null, null, null)).status()).isEqualTo(400);
        assertThat(api().post(url, admin, promo("Espaços", 10, null, null, "   ")).status()).isEqualTo(400);
        for (Object bad : new Object[]{0, 0.5, 91, 100, -5, 15.555}) {
            assertThat(api().post(url, admin, promo("Percentual", bad, null, null, null, item)).status())
                    .as("percent %s", bad).isEqualTo(400);
        }
        assertThat(api().post(url, admin, promo("", 10, null, null, null, item)).status()).as("blank name").isEqualTo(400);
        assertThat(api().post(url, admin, promo("x".repeat(101), 10, null, null, null, item)).status()).isEqualTo(400);
        assertThat(api().post(url, admin, promo("Fim antes do início", 10, in(5), in(2), null, item)).status()).isEqualTo(400);
        assertThat(api().post(url, admin, promo("Fim no passado", 10, null,
                LocalDateTime.now().minusDays(1).withNano(0).toString(), null, item)).status()).isEqualTo(400);
        assertThat(api().post(url, admin, map("name", "Produto fantasma", "discountPercent", 10,
                "productIds", List.of(999999999L))).status()).isEqualTo(404);
        assertThat(salePrice(item)).isNull();
    }

    @Test
    void theCartTheSummaryAndTheOrderUseTheSalePriceAndTheCouponStacksOnIt() {
        Item item = fixtures().product("200.00", 10);
        createPromo(promo("Outono " + uid(), 25, null, in(2), null, item));
        Customer customer = fixtures().customer();
        long addressId = fixtures().address(customer.auth());
        fixtures().addToCart(customer.auth(), item, 2);
        String coupon = "STK" + uid().toUpperCase();
        api().post("/api/admin/coupons", fixtures().admin(), map("code", coupon, "discountType", "PERCENTAGE",
                "discountValue", 10, "maxUses", 5));
        api().post("/api/cart/coupon", customer.auth(), map("code", coupon));

        Res cart = api().get("/api/cart", customer.auth());
        assertThat(cart.money("$.items[0].unitPrice")).isEqualByComparingTo("150.00");
        assertThat(cart.money("$.items[0].listPrice")).isEqualByComparingTo("200.00");
        assertThat(cart.<String>at("$.items[0].promotionName")).startsWith("Outono");
        assertThat(cart.money("$.subtotal")).as("2 x 150").isEqualByComparingTo("300.00");
        assertThat(cart.money("$.discount")).as("10% of the already discounted subtotal").isEqualByComparingTo("30.00");

        Res summary = api().get("/api/checkout/summary?addressId=" + addressId + "&shippingMethod=ECONOMICO", customer.auth());
        assertThat(summary.money("$.total")).as("300 - 30 + 15 shipping").isEqualByComparingTo("285.00");

        Res placed = api().post("/api/orders", customer.auth(), map("addressId", addressId, "shippingMethod", "ECONOMICO",
                "expectedTotal", new BigDecimal("285.00"), "payment", Fixtures.payment(Fixtures.APPROVED_CARD)));
        assertThat(placed.status()).isEqualTo(201);
        assertThat(placed.money("$.total")).isEqualByComparingTo("285.00");
        assertThat(placed.money("$.items[0].unitPrice")).isEqualByComparingTo("150.00");
        assertThat(placed.money("$.items[0].listPrice")).isEqualByComparingTo("200.00");
        assertThat(placed.<String>at("$.items[0].promotionName")).startsWith("Outono");
    }

    @Test
    void anOrderKeepsWhatWasPaidEvenAfterThePromotionIsEndedOrDeleted() {
        Item item = fixtures().product("100.00", 10);
        long promotion = createPromo(promo("Relâmpago " + uid(), 40, null, in(1), null, item));
        Customer customer = fixtures().customer();
        long orderId = fixtures().buyOk(customer, item, 1);
        assertThat(api().get("/api/orders/" + orderId, customer.auth()).money("$.items[0].unitPrice"))
                .isEqualByComparingTo("60.00");

        assertThat(api().delete("/api/admin/promotions/" + promotion, fixtures().admin()).status()).isEqualTo(204);

        Res order = api().get("/api/orders/" + orderId, customer.auth());
        assertThat(order.money("$.items[0].unitPrice")).as("paid").isEqualByComparingTo("60.00");
        assertThat(order.money("$.items[0].listPrice")).as("normal price at the time").isEqualByComparingTo("100.00");
        assertThat(order.<String>at("$.items[0].promotionName")).startsWith("Relâmpago");
        assertThat(order.money("$.total")).isEqualByComparingTo("75.00");
        assertThat(salePrice(item)).isNull();
        assertThat(api().delete("/api/admin/promotions/" + promotion, fixtures().admin()).status()).isEqualTo(404);
    }

    @Test
    void ifThePromotionEndsBetweenTheSummaryAndThePaymentTheCustomerIsNotChargedAnotherAmount() {
        Item item = fixtures().product("100.00", 10);
        long promotion = createPromo(promo("Acaba " + uid(), 20, null, in(1), null, item));
        Customer customer = fixtures().customer();
        long addressId = fixtures().address(customer.auth());
        fixtures().addToCart(customer.auth(), item, 1);
        BigDecimal seen = api().get("/api/checkout/summary?addressId=" + addressId + "&shippingMethod=ECONOMICO",
                customer.auth()).money("$.total");
        assertThat(seen).isEqualByComparingTo("95.00");

        endNow(promotion);                                          // the clock runs out while the customer types

        Res refused = api().post("/api/orders", customer.auth(), map("addressId", addressId, "shippingMethod", "ECONOMICO",
                "expectedTotal", seen, "payment", Fixtures.payment(Fixtures.APPROVED_CARD)));
        assertThat(refused.status()).isEqualTo(409);
        assertThat(fixtures().stock(item)).as("nothing was reserved").isEqualTo(10);
        BigDecimal now = api().get("/api/checkout/summary?addressId=" + addressId + "&shippingMethod=ECONOMICO",
                customer.auth()).money("$.total");
        assertThat(now).isEqualByComparingTo("115.00");
        assertThat(api().post("/api/orders", customer.auth(), map("addressId", addressId, "shippingMethod", "ECONOMICO",
                "expectedTotal", now, "payment", Fixtures.payment(Fixtures.APPROVED_CARD))).status()).isEqualTo(201);
    }

    @Test
    void visitorsSeeThePromotionToo() {
        Item item = fixtures().product("100.00", 10);
        createPromo(promo("Visitante " + uid(), 30, null, in(1), null, item));
        Auth guest = Auth.guest("g" + java.util.UUID.randomUUID().toString().replace("-", "") + "x");
        fixtures().addToCart(guest, item, 1);

        assertThat(api().get("/api/cart", guest).money("$.items[0].unitPrice")).isEqualByComparingTo("70.00");
        assertThat(api().get("/api/checkout/summary?state=SP&shippingMethod=ECONOMICO", guest).money("$.total"))
                .isEqualByComparingTo("85.00");
    }

    @Test
    void onlyAdminsManagePromotions() {
        Item item = fixtures().product("100.00", 10);
        Customer customer = fixtures().customer();

        assertThat(api().post("/api/admin/promotions", customer.auth(), promo("X", 10, null, null, null, item)).status())
                .isEqualTo(403);
        assertThat(api().post("/api/admin/promotions", Auth.NONE, promo("X", 10, null, null, null, item)).status())
                .isEqualTo(401);
        assertThat(api().get("/api/admin/promotions", customer.auth()).status()).isEqualTo(403);
    }
}
