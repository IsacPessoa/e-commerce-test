package br.com.ecommerce.backend.it;

import br.com.ecommerce.backend.it.Api.Auth;
import br.com.ecommerce.backend.it.Api.Res;
import br.com.ecommerce.backend.it.Fixtures.Customer;
import br.com.ecommerce.backend.it.Fixtures.Item;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static br.com.ecommerce.backend.it.Api.map;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

class OrderFlowIT extends AbstractIT {

    private String newCoupon(int percent, Integer maxUses) {
        String code = "IT" + uid().toUpperCase();
        Res res = api().post("/api/admin/coupons", fixtures().admin(), map(
                "code", code, "discountType", "PERCENTAGE", "discountValue", percent, "maxUses", maxUses));
        assertThat(res.status()).isEqualTo(201);
        return code;
    }

    private Res order(Auth auth, long addressId, String card) {
        return api().post("/api/orders", auth, map("addressId", addressId, "shippingMethod", "ECONOMICO",
                "payment", Fixtures.payment(card)));
    }

    private Res adminStatus(long orderId, Object body) {
        return api().post("/api/admin/orders/" + orderId + "/status", fixtures().admin(), body);
    }

    private long ship(long orderId) {
        assertThat(adminStatus(orderId, map("status", "SHIPPED", "carrier", "Correios",
                "trackingCode", "AA123456789BR")).status()).isEqualTo(200);
        return orderId;
    }

    private long advanceToShipped(long orderId) {
        assertThat(adminStatus(orderId, map("status", "PROCESSING")).status()).isEqualTo(200);
        return ship(orderId);
    }

    // ---- placing and canceling --------------------------------------------------------------------------

    @Test
    void anOrderReservesStockAppliesTheCouponAndCancelingGivesEverythingBack() {
        Item item = fixtures().product("100.00", 5);
        String coupon = newCoupon(10, 5);
        Customer customer = fixtures().customer();
        long addressId = fixtures().address(customer.auth());
        fixtures().addToCart(customer.auth(), item, 2);
        assertThat(api().post("/api/cart/coupon", customer.auth(), map("code", coupon)).status()).isEqualTo(200);

        Res placed = order(customer.auth(), addressId, Fixtures.APPROVED_CARD);

        assertThat(placed.status()).isEqualTo(201);
        long orderId = ((Number) placed.at("$.id")).longValue();
        // 2 x 100 = 200; coupon 10% = 20; shipping to SP = 15  ->  195
        assertThat(placed.money("$.subtotal")).isEqualByComparingTo("200.00");
        assertThat(placed.money("$.discount")).isEqualByComparingTo("20.00");
        assertThat(placed.money("$.shippingPrice")).isEqualByComparingTo("15.00");
        assertThat(placed.money("$.total")).isEqualByComparingTo("195.00");
        assertThat(placed.<String>at("$.status")).isEqualTo("PAID");
        assertThat(placed.isNull("$.accessToken")).as("account orders have no guest link").isTrue();
        assertThat(fixtures().stock(item)).isEqualTo(3);
        assertThat(fixtures().ledgerSum(item)).isEqualTo(3);
        assertThat(fixtures().couponUses(coupon)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from stock_movements where order_id = ? and reason = 'SALE'",
                Integer.class, orderId)).isEqualTo(1);
        assertThat(api().get("/api/cart", customer.auth()).<List<Object>>at("$.items")).as("cart emptied").isEmpty();

        Res canceled = api().post("/api/orders/" + orderId + "/cancel", customer.auth(), "");

        assertThat(canceled.status()).isEqualTo(200);
        assertThat(canceled.<String>at("$.status")).isEqualTo("CANCELED");
        assertThat(fixtures().stock(item)).isEqualTo(5);
        assertThat(fixtures().ledgerSum(item)).isEqualTo(5);
        assertThat(fixtures().couponUses(coupon)).isZero();
        assertThat(canceled.<String>first("$.timeline[-1:].note")).contains("Refund issued");
        assertThat(api().post("/api/orders/" + orderId + "/cancel", customer.auth(), "").status())
                .as("a canceled order cannot be canceled again").isEqualTo(409);
        assertThat(fixtures().stock(item)).as("and the stock is not given back twice").isEqualTo(5);
    }

    @Test
    void aDeclinedCardChangesNothing() {
        Item item = fixtures().product("100.00", 5);
        String coupon = newCoupon(10, 5);
        Customer customer = fixtures().customer();
        long addressId = fixtures().address(customer.auth());
        fixtures().addToCart(customer.auth(), item, 2);
        api().post("/api/cart/coupon", customer.auth(), map("code", coupon));

        Res declined = order(customer.auth(), addressId, Fixtures.DECLINED_CARD);

        assertThat(declined.status()).isEqualTo(402);
        assertThat(fixtures().stock(item)).as("stock not reserved").isEqualTo(5);
        assertThat(fixtures().ledgerSum(item)).isEqualTo(5);
        assertThat(fixtures().couponUses(coupon)).as("coupon not consumed").isZero();
        assertThat(api().get("/api/cart", customer.auth()).<List<Object>>at("$.items")).as("cart kept").hasSize(1);
        assertThat(jdbc.queryForObject("select count(*) from orders o join users u on u.id = o.user_id where u.email = ?",
                Integer.class, customer.email())).isZero();
    }

    @Test
    void invalidOrdersAreRefusedBeforeTouchingAnything() {
        Item item = fixtures().product("100.00", 5);
        Customer customer = fixtures().customer();
        Customer stranger = fixtures().customer();
        long myAddress = fixtures().address(customer.auth());
        long strangersAddress = fixtures().address(stranger.auth());

        assertThat(order(customer.auth(), myAddress, Fixtures.APPROVED_CARD).status()).as("empty cart").isEqualTo(409);
        fixtures().addToCart(customer.auth(), item, 1);
        assertThat(order(customer.auth(), strangersAddress, Fixtures.APPROVED_CARD).status())
                .as("someone else's address").isEqualTo(404);
        assertThat(order(customer.auth(), 999999999L, Fixtures.APPROVED_CARD).status()).isEqualTo(404);
        assertThat(api().post("/api/orders", customer.auth(), map("addressId", myAddress, "shippingMethod", "ECONOMICO"))
                .status()).as("no payment").isEqualTo(400);
        assertThat(api().post("/api/orders", customer.auth(), map("shippingMethod", "ECONOMICO",
                "payment", Fixtures.payment(Fixtures.APPROVED_CARD))).status()).as("no address").isEqualTo(400);
        assertThat(api().post("/api/orders", customer.auth(), map("addressId", myAddress, "shippingMethod", "DRONE",
                "payment", Fixtures.payment(Fixtures.APPROVED_CARD))).status()).isEqualTo(400);
        assertThat(api().post("/api/orders", Auth.NONE, map("shippingMethod", "ECONOMICO",
                "payment", Fixtures.payment(Fixtures.APPROVED_CARD))).status())
                .as("a visitor must send the address and contact").isEqualTo(400);

        assertThat(fixtures().stock(item)).isEqualTo(5);
    }

    @Test
    void theOrderIsRefusedWhenThePriceChangedSinceTheCustomerSawIt() {
        Item item = fixtures().product("100.00", 5);
        Customer customer = fixtures().customer();
        long addressId = fixtures().address(customer.auth());
        fixtures().addToCart(customer.auth(), item, 1);

        Res stale = api().post("/api/orders", customer.auth(), map("addressId", addressId, "shippingMethod", "ECONOMICO",
                "expectedTotal", new BigDecimal("90.00"), "payment", Fixtures.payment(Fixtures.APPROVED_CARD)));

        assertThat(stale.status()).isEqualTo(409);
        assertThat(stale.message()).contains("Prices changed");
        assertThat(fixtures().stock(item)).isEqualTo(5);
        Res right = api().post("/api/orders", customer.auth(), map("addressId", addressId, "shippingMethod", "ECONOMICO",
                "expectedTotal", new BigDecimal("115.00"), "payment", Fixtures.payment(Fixtures.APPROVED_CARD)));
        assertThat(right.status()).isEqualTo(201);
    }

    @Test
    void anItemThatBecameUnavailableBlocksTheOrder() {
        Item item = fixtures().product("100.00", 5);
        Customer customer = fixtures().customer();
        long addressId = fixtures().address(customer.auth());
        fixtures().addToCart(customer.auth(), item, 3);
        // Meanwhile an admin takes stock out (a loss) and the product is no longer sellable in that quantity.
        api().post("/api/admin/variations/" + item.variationId() + "/stock-movements", fixtures().admin(),
                map("reason", "LOSS", "delta", -4, "note", "quebra"));

        Res res = order(customer.auth(), addressId, Fixtures.APPROVED_CARD);

        assertThat(res.status()).isEqualTo(409);
        assertThat(fixtures().stock(item)).isEqualTo(1);
    }

    // ---- who can see what -------------------------------------------------------------------------------

    @Test
    void customersSeeOnlyTheirOwnOrders() {
        Item item = fixtures().product("100.00", 5);
        Customer owner = fixtures().customer();
        Customer other = fixtures().customer();
        long orderId = fixtures().buyOk(owner, item, 1);

        assertThat(api().get("/api/orders/" + orderId, owner.auth()).status()).isEqualTo(200);
        assertThat(api().get("/api/orders/" + orderId, other.auth()).status()).isEqualTo(404);
        assertThat(api().post("/api/orders/" + orderId + "/cancel", other.auth(), "").status()).isEqualTo(404);
        assertThat(api().get("/api/orders", other.auth()).<List<Object>>at("$")).isEmpty();
        assertThat(api().get("/api/orders", owner.auth()).<List<Object>>at("$")).hasSize(1);
        assertThat(api().get("/api/orders/" + orderId, Auth.NONE).status()).isEqualTo(401);
        assertThat(fixtures().orderStatus(orderId)).isEqualTo("PAID");
    }

    // ---- the status machine, tracking and e-mails -------------------------------------------------------

    @Test
    void theStatusMachineOnlyAllowsTheValidSteps() {
        Item item = fixtures().product("100.00", 9);
        Customer customer = fixtures().customer();
        long id = fixtures().buyOk(customer, item, 1);

        assertThat(adminStatus(id, map("status", "SHIPPED", "carrier", "Correios", "trackingCode", "AA123456789BR")).status())
                .as("PAID -> SHIPPED skips a step").isEqualTo(409);
        assertThat(adminStatus(id, map("status", "DELIVERED")).status()).isEqualTo(409);
        assertThat(adminStatus(id, map("status", "PAID")).status())
                .as("only the payment provider can mark an order as paid").isEqualTo(400);
        assertThat(adminStatus(id, map("status", "AWAITING_PAYMENT")).status()).isEqualTo(409);
        assertThat(adminStatus(id, map("status", "PROCESSING")).status()).isEqualTo(200);
        assertThat(adminStatus(id, map("status", "PROCESSING")).status()).as("same status again").isEqualTo(409);

        ship(id);
        assertThat(api().post("/api/orders/" + id + "/cancel", customer.auth(), "").status())
                .as("a shipped order cannot be canceled").isEqualTo(409);
        assertThat(adminStatus(id, map("status", "CANCELED")).status()).isEqualTo(409);
        assertThat(adminStatus(id, map("status", "DELIVERED")).status()).isEqualTo(200);
        for (String status : List.of("AWAITING_PAYMENT", "PROCESSING", "SHIPPED", "DELIVERED", "CANCELED")) {
            Object body = status.equals("SHIPPED")
                    ? map("status", status, "carrier", "Correios", "trackingCode", "AA123456789BR")
                    : map("status", status);
            assertThat(adminStatus(id, body).status()).as("delivered is final: %s", status).isEqualTo(409);
        }
        assertThat(fixtures().orderStatus(id)).isEqualTo("DELIVERED");
        assertThat(fixtures().stock(item)).as("delivery does not touch the stock").isEqualTo(8);
    }

    @Test
    void anAdminCanCancelUntilItIsShippedAndTheCustomerIsRefunded() {
        Item item = fixtures().product("100.00", 4);
        Customer customer = fixtures().customer();
        long id = fixtures().buyOk(customer, item, 3);
        assertThat(fixtures().stock(item)).isEqualTo(1);
        adminStatus(id, map("status", "PROCESSING"));

        Res canceled = adminStatus(id, map("status", "CANCELED", "note", "Sem como entregar"));

        assertThat(canceled.status()).isEqualTo(200);
        assertThat(fixtures().stock(item)).isEqualTo(4);
        assertThat(fixtures().ledgerSum(item)).isEqualTo(4);
        assertThat(canceled.<String>first("$.timeline[-1:].note")).contains("Sem como entregar").contains("Refund");
        assertThat(jdbc.queryForObject("select created_by from stock_movements where order_id = ? and reason = 'CANCELLATION'",
                Long.class, id)).as("the cancellation is attributed to the admin").isNotNull();
    }

    @Test
    void shippingRequiresAValidCarrierAndCodeAndNothingElseDoes() {
        Item item = fixtures().product("100.00", 9);
        long id = fixtures().buyOk(fixtures().customer(), item, 1);
        adminStatus(id, map("status", "PROCESSING"));

        assertThat(adminStatus(id, map("status", "SHIPPED")).status()).as("no data").isEqualTo(400);
        assertThat(adminStatus(id, map("status", "SHIPPED", "carrier", "Correios")).status()).isEqualTo(400);
        assertThat(adminStatus(id, map("status", "SHIPPED", "carrier", "Correios", "trackingCode", "12345")).status())
                .as("not an S10 code").isEqualTo(400);
        assertThat(adminStatus(id, map("status", "SHIPPED", "carrier", "Jadlog", "trackingCode", "ABCDE12345",
                "trackingUrl", "javascript:alert(1)")).status()).as("script link").isEqualTo(400);
        assertThat(adminStatus(id, map("status", "SHIPPED", "carrier", "Jadlog", "trackingCode", "ABCDE12345",
                "trackingUrl", "/relativo")).status()).isEqualTo(400);
        assertThat(adminStatus(id, map("status", "SHIPPED", "carrier", "Jadlog", "trackingCode", "ABC<script>")).status())
                .isEqualTo(400);
        assertThat(fixtures().orderStatus(id)).as("every refusal left it in PROCESSING").isEqualTo("PROCESSING");
        assertThat(adminStatus(id, map("status", "PROCESSING", "carrier", "Correios", "trackingCode", "AA123456789BR"))
                .status()).as("tracking only goes with SHIPPED").isEqualTo(400);

        Res shipped = adminStatus(id, map("status", "SHIPPED", "carrier", " Correios ", "trackingCode", " aa 123456789 br "));

        assertThat(shipped.status()).isEqualTo(200);
        assertThat(shipped.<String>at("$.shipment.trackingCode")).isEqualTo("AA123456789BR");
        assertThat(shipped.<String>at("$.shipment.carrier")).isEqualTo("Correios");
        assertThat(shipped.<String>at("$.shipment.trackingUrl")).contains("AA123456789BR").startsWith("https://");
    }

    @Test
    void trackingCanBeCorrectedOnlyWhileTheOrderIsOnItsWay() {
        Item item = fixtures().product("100.00", 9);
        Customer customer = fixtures().customer();
        long id = fixtures().buyOk(customer, item, 1);
        String url = "/api/admin/orders/" + id + "/tracking";
        Map<String, Object> fix = map("carrier", "Jadlog", "trackingCode", "10-0412345678");

        assertThat(api().put(url, fixtures().admin(), fix).status()).as("not shipped yet").isEqualTo(409);
        advanceToShipped(id);
        assertThat(api().put(url, customer.auth(), fix).status()).isEqualTo(403);
        assertThat(api().put(url, fixtures().admin(), map("carrier", "Correios", "trackingCode", "xx")).status())
                .isEqualTo(400);

        Res fixed = api().put(url, fixtures().admin(), fix);

        assertThat(fixed.status()).isEqualTo(200);
        assertThat(fixed.<String>at("$.shipment.carrier")).isEqualTo("Jadlog");
        assertThat(api().get("/api/orders/" + id, customer.auth()).<String>at("$.shipment.trackingCode"))
                .as("the customer sees the corrected code").isEqualTo("10-0412345678");
        adminStatus(id, map("status", "DELIVERED"));
        assertThat(api().put(url, fixtures().admin(), fix).status()).as("delivered: frozen").isEqualTo(409);
    }

    @Test
    void theCustomerIsEmailedAtEachStepWithTheTrackingDetails() {
        Item item = fixtures().product("100.00", 9);
        Customer customer = fixtures().customer();
        long id = fixtures().buyOk(customer, item, 1);

        verify(emailService, timeout(5000)).send(eq(customer.email()), contains("PED-" + id + " confirmed"), anyString());

        advanceToShipped(id);

        ArgumentCaptor<String> text = ArgumentCaptor.forClass(String.class);
        verify(emailService, timeout(5000)).send(eq(customer.email()), contains("on its way"), text.capture());
        assertThat(text.getValue()).contains("AA123456789BR").contains("Correios").contains("https://");
        verify(emailService, timeout(5000)).send(eq(customer.email()), contains("preparing"), anyString());
    }

    // ---- guest orders -----------------------------------------------------------------------------------

    private Res guestOrder(String cartToken, String email, Item item, int quantity) {
        fixtures().addToCart(Auth.guest(cartToken), item, quantity);
        return api().post("/api/orders", Auth.guest(cartToken), map(
                "address", Fixtures.addressBody("sp"),
                "guest", map("name", "  Visitante Teste ", "email", email),
                "shippingMethod", "ECONOMICO", "payment", Fixtures.payment(Fixtures.APPROVED_CARD)));
    }

    private static String token() {
        return "t" + java.util.UUID.randomUUID().toString().replace("-", "") + "x";   // 34 safe characters
    }

    @Test
    void aVisitorBuysFollowsAndCancelsWithTheSignedLink() {
        Item item = fixtures().product("100.00", 5);
        String email = "  Visitante-" + uid() + "@Teste.Local ";
        String normalized = email.trim().toLowerCase();

        Res placed = guestOrder(token(), email, item, 2);

        assertThat(placed.status()).isEqualTo(201);
        long id = ((Number) placed.at("$.id")).longValue();
        String link = placed.at("$.accessToken");
        assertThat(link).startsWith(id + ".");
        assertThat(jdbc.queryForMap("select guest_name, guest_email, user_id from orders where id = ?", id))
                .containsEntry("guest_name", "Visitante Teste").containsEntry("guest_email", normalized)
                .containsEntry("user_id", null);
        assertThat(placed.<String>at("$.shippingAddress.state")).as("normalized").isEqualTo("SP");
        assertThat(fixtures().stock(item)).isEqualTo(3);
        verify(emailService, timeout(5000)).send(eq(normalized), contains("confirmed"), contains("/pedido/" + link));

        Res followed = api().get("/api/orders/guest/" + link, Auth.NONE);
        assertThat(followed.status()).isEqualTo(200);
        assertThat(followed.isNull("$.accessToken")).as("the link is not repeated in the response").isTrue();

        assertThat(api().post("/api/orders/guest/" + link + "/cancel", Auth.NONE, "").status()).isEqualTo(200);
        assertThat(fixtures().stock(item)).isEqualTo(5);
        assertThat(fixtures().ledgerSum(item)).isEqualTo(5);
        assertThat(api().post("/api/orders/guest/" + link + "/cancel", Auth.NONE, "").status()).isEqualTo(409);
    }

    @Test
    void theOrderLinkCannotBeForgedTamperedOrUsedOnAnotherOrder() {
        Item item = fixtures().product("100.00", 9);
        Res first = guestOrder(token(), "g1-" + uid() + "@teste.local", item, 1);
        Res second = guestOrder(token(), "g2-" + uid() + "@teste.local", item, 1);
        long firstId = ((Number) first.at("$.id")).longValue();
        long secondId = ((Number) second.at("$.id")).longValue();
        String signature = first.<String>at("$.accessToken").substring(String.valueOf(firstId).length() + 1);
        long accountOrder = fixtures().buyOk(fixtures().customer(), item, 1);

        assertThat(api().get("/api/orders/guest/" + secondId + "." + signature, Auth.NONE).status())
                .as("first order's signature on the second order").isEqualTo(404);
        assertThat(api().get("/api/orders/guest/" + firstId + "." + signature + "x", Auth.NONE).status()).isEqualTo(404);
        assertThat(api().get("/api/orders/guest/" + firstId + ".", Auth.NONE).status()).isEqualTo(404);
        assertThat(api().get("/api/orders/guest/lixo", Auth.NONE).status()).isEqualTo(404);
        assertThat(api().get("/api/orders/guest/999999999." + signature, Auth.NONE).status()).isEqualTo(404);
        assertThat(api().get("/api/orders/guest/" + accountOrder + "." + signature, Auth.NONE).status())
                .as("account orders never open through a link").isEqualTo(404);
        assertThat(api().post("/api/orders/guest/" + secondId + "." + signature + "/cancel", Auth.NONE, "").status())
                .isEqualTo(404);
        assertThat(fixtures().orderStatus(secondId)).isEqualTo("PAID");
    }

    @Test
    void visitorOrdersNeedValidContactAndAddress() {
        Item item = fixtures().product("100.00", 5);
        String token = token();
        fixtures().addToCart(Auth.guest(token), item, 1);

        Res badEmail = api().post("/api/orders", Auth.guest(token), map("address", Fixtures.addressBody("SP"),
                "guest", map("name", "V", "email", "nao-e-email"), "shippingMethod", "ECONOMICO",
                "payment", Fixtures.payment(Fixtures.APPROVED_CARD)));
        Res badCep = api().post("/api/orders", Auth.guest(token), map(
                "address", map("recipient", "V", "cep", "123", "street", "Rua", "number", "1", "neighborhood", "B",
                        "city", "C", "state", "SP"),
                "guest", map("name", "V", "email", "v@teste.local"), "shippingMethod", "ECONOMICO",
                "payment", Fixtures.payment(Fixtures.APPROVED_CARD)));
        Res badState = api().post("/api/orders", Auth.guest(token), map("address", Fixtures.addressBody("ZZ"),
                "guest", map("name", "V", "email", "v@teste.local"), "shippingMethod", "ECONOMICO",
                "payment", Fixtures.payment(Fixtures.APPROVED_CARD)));
        Res noContact = api().post("/api/orders", Auth.guest(token), map("address", Fixtures.addressBody("SP"),
                "shippingMethod", "ECONOMICO", "payment", Fixtures.payment(Fixtures.APPROVED_CARD)));

        assertThat(List.of(badEmail.status(), badCep.status(), badState.status(), noContact.status())).containsOnly(400);
        assertThat(fixtures().stock(item)).isEqualTo(5);
    }

    @Test
    void theAdminSeesVisitorOrdersMarkedAsSuch() {
        Item item = fixtures().product("100.00", 5);
        String email = "admin-ve-" + uid() + "@teste.local";
        long id = ((Number) guestOrder(token(), email, item, 1).at("$.id")).longValue();

        Res detail = api().get("/api/admin/orders/" + id, fixtures().admin());

        assertThat(detail.<Boolean>at("$.guest")).isTrue();
        assertThat(detail.<String>at("$.customerEmail")).isEqualTo(email);
        assertThat(detail.<String>at("$.customerName")).isEqualTo("Visitante Teste");
        assertThat(detail.isNull("$.order.accessToken")).as("the admin screen never carries the secret link").isTrue();
        Res list = api().get("/api/admin/orders?status=PAID&size=100", fixtures().admin());
        assertThat(list.<List<Boolean>>at("$.content[?(@.id==" + id + ")].guest")).containsExactly(true);
        assertThat(jdbc.queryForObject("select count(*) from stock_movements where order_id = ? and created_by is null",
                Integer.class, id)).as("the sale has no user behind it").isEqualTo(1);
    }

}
