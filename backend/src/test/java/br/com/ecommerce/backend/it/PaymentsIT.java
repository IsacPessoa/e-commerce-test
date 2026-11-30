package br.com.ecommerce.backend.it;

import br.com.ecommerce.backend.client.StripeSignature;
import br.com.ecommerce.backend.it.Api.Auth;
import br.com.ecommerce.backend.it.Api.Res;
import br.com.ecommerce.backend.it.Fixtures.Customer;
import br.com.ecommerce.backend.it.Fixtures.Item;
import br.com.ecommerce.backend.service.PaymentExpiryJob;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;

import java.time.Instant;
import java.util.List;
import java.util.concurrent.Callable;

import static br.com.ecommerce.backend.it.Api.map;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

/**
 * The asynchronous side of payments: an order that waits, a provider notification that settles it, and everything that
 * can go wrong in between (a repeated notification, a forged one, a payment that arrives after the deadline, a payment
 * and the deadline at the same instant). Runs against the simulated provider; the notification endpoint is Stripe's, fed
 * with payloads signed the way Stripe signs them.
 */
class PaymentsIT extends AbstractIT {

    @Autowired
    private StripeSignature signature;

    @Autowired
    private PaymentExpiryJob expiryJob;

    // ---- helpers ----------------------------------------------------------------------------------------

    private Res placePix(Customer customer, long addressId) {
        return api().post("/api/orders", customer.auth(), map("addressId", addressId, "shippingMethod", "ECONOMICO",
                "payment", map("method", "PIX")));
    }

    /** A customer with a Pix order for {@code quantity} of the item, still unpaid. */
    private PendingOrder pendingPix(Item item, int quantity) {
        Customer customer = fixtures().customer();
        long addressId = fixtures().address(customer.auth());
        assertThat(fixtures().addToCart(customer.auth(), item, quantity).status()).isEqualTo(200);
        Res placed = placePix(customer, addressId);
        assertThat(placed.status()).as("place Pix order: %s", placed.body()).isEqualTo(201);
        return new PendingOrder(customer, ((Number) placed.at("$.id")).longValue(), placed.at("$.payment.transactionId"));
    }

    private record PendingOrder(Customer customer, long id, String reference) {
    }

    private Res order(PendingOrder o) {
        return api().get("/api/orders/" + o.id(), o.customer().auth());
    }

    private String paymentStatus(long orderId) {
        return jdbc.queryForObject("select payment_status from orders where id = ?", String.class, orderId);
    }

    private int historyCount(long orderId, String status) {
        return jdbc.queryForObject("select count(*) from order_status_history where order_id = ? and status = ?",
                Integer.class, orderId, status);
    }

    private void expire(long orderId) {
        jdbc.update("update orders set payment_expires_at = now() - interval '1 minute' where id = ?", orderId);
    }

    private int webhook(String type, String eventId, String reference, String extraObjectFields, String headerOverride)
            throws Exception {
        String payload = "{\"id\":\"" + eventId + "\",\"type\":\"" + type + "\",\"data\":{\"object\":{\"id\":\""
                + reference + "\"" + extraObjectFields + "}}}";
        String header = headerOverride != null ? headerOverride : signature.header(payload, Instant.now());
        return mockMvc.perform(post("/api/webhooks/stripe").header("Stripe-Signature", header)
                        .contentType(MediaType.APPLICATION_JSON).content(payload))
                .andReturn().getResponse().getStatus();
    }

    private int signedWebhook(String type, String reference) throws Exception {
        return webhook(type, "evt_" + uid(), reference, "", null);
    }

    private void assertLedgerMatchesStock(Item item) {
        assertThat(fixtures().ledgerSum(item)).isEqualTo(fixtures().stock(item));
    }

    // ---- what the checkout is told ----------------------------------------------------------------------

    @Test
    void theCheckoutLearnsWhichProviderAndMethodsAreOffered() {
        Res config = api().get("/api/payments/config", Auth.NONE);

        assertThat(config.status()).isEqualTo(200);
        assertThat(config.<String>at("$.provider")).isEqualTo("FAKE");
        assertThat(config.<List<String>>at("$.methods")).containsExactly("CARD", "PIX");
        assertThat(config.isNull("$.publishableKey")).isTrue();
        assertThat(config.<Integer>at("$.expiryMinutes")).isEqualTo(30);
    }

    // ---- a Pix order waits, then is paid ----------------------------------------------------------------

    @Test
    void aPixOrderHoldsTheStockAndStaysUnpaidUntilTheProviderConfirms() {
        Item item = fixtures().product("100.00", 5);
        Res dashboardBefore = api().get("/api/admin/dashboard?days=7", fixtures().admin());

        PendingOrder pending = pendingPix(item, 2);

        Res placed = order(pending);
        assertThat(placed.<String>at("$.status")).isEqualTo("AWAITING_PAYMENT");
        assertThat(placed.<String>at("$.payment.status")).isEqualTo("PENDING");
        assertThat(placed.<String>at("$.payment.method")).isEqualTo("PIX");
        assertThat(placed.<String>at("$.payment.pixCode")).startsWith("000201");
        assertThat(placed.isNull("$.payment.expiresAt")).isFalse();
        assertThat(placed.isNull("$.payment.clientSecret")).as("a Pix has no card secret").isTrue();
        assertThat(fixtures().stock(item)).as("the stock is reserved while waiting").isEqualTo(3);
        assertLedgerMatchesStock(item);
        assertThat(api().get("/api/cart", pending.customer().auth()).<List<Object>>at("$.items")).as("cart emptied").isEmpty();

        // An unpaid order is not a sale.
        Res dashboardAfter = api().get("/api/admin/dashboard?days=7", fixtures().admin());
        assertThat(dashboardAfter.money("$.sales.revenue")).isEqualByComparingTo(dashboardBefore.money("$.sales.revenue"));

        // The customer is told it is waiting, and is not told it is confirmed.
        verify(emailService, timeout(5000)).send(eq(pending.customer().email()),
                contains("PED-" + pending.id() + ": waiting for your payment"), anyString());
        verify(emailService, never()).send(eq(pending.customer().email()),
                contains("PED-" + pending.id() + " confirmed"), anyString());
    }

    @Test
    void whenThePixIsPaidTheOrderBecomesPaidAndTheCustomerIsTold() {
        Item item = fixtures().product("100.00", 5);
        PendingOrder pending = pendingPix(item, 1);

        assertThat(api().post("/api/payments/fake/" + pending.reference() + "/pay", Auth.NONE, "").status()).isEqualTo(204);

        Res paid = order(pending);
        assertThat(paid.<String>at("$.status")).isEqualTo("PAID");
        assertThat(paid.<String>at("$.payment.status")).isEqualTo("PAID");
        assertThat(paid.isNull("$.payment.pixCode")).as("nothing left to pay").isTrue();
        assertThat(paid.<List<String>>at("$.timeline[*].note")).anyMatch(note -> note.contains("Payment approved (Pix)"));
        assertThat(fixtures().stock(item)).isEqualTo(4);
        verify(emailService, timeout(5000)).send(eq(pending.customer().email()),
                contains("PED-" + pending.id() + " confirmed"), contains("Paid with Pix"));

        // From here on it is an ordinary paid order.
        assertThat(api().post("/api/admin/orders/" + pending.id() + "/status", fixtures().admin(),
                map("status", "PROCESSING")).status()).isEqualTo(200);
    }

    @Test
    void payingTheSamePixAgainChangesNothing() {
        Item item = fixtures().product("100.00", 5);
        PendingOrder pending = pendingPix(item, 1);

        api().post("/api/payments/fake/" + pending.reference() + "/pay", Auth.NONE, "");
        api().post("/api/payments/fake/" + pending.reference() + "/pay", Auth.NONE, "");

        assertThat(historyCount(pending.id(), "PAID")).isEqualTo(1);
        assertThat(order(pending).<String>at("$.status")).isEqualTo("PAID");
    }

    @Test
    void anUnknownPaymentIsNotFound() {
        assertThat(api().post("/api/payments/fake/fake_pix_nothing/pay", Auth.NONE, "").status()).isEqualTo(404);
    }

    @Test
    void anUnpaidOrderHoldsTheLastUnitAgainstOtherBuyers() {
        Item item = fixtures().product("100.00", 1);
        pendingPix(item, 1);

        Customer other = fixtures().customer();
        assertThat(fixtures().addToCart(other.auth(), item, 1).status()).as("stock is already reserved").isEqualTo(409);
        assertThat(fixtures().stock(item)).isZero();
    }

    @Test
    void aVisitorFollowsAndPaysAPixOrderThroughTheirLink() {
        Item item = fixtures().product("100.00", 3);
        String cartToken = "guest-" + uid() + "-cart-token-0123456789abcdef";
        fixtures().addToCart(Auth.guest(cartToken), item, 1);

        Res placed = api().post("/api/orders", Auth.guest(cartToken), map(
                "address", Fixtures.addressBody("SP"), "guest", map("name", "Visitante", "email", "v-" + uid() + "@teste.local"),
                "shippingMethod", "ECONOMICO", "payment", map("method", "PIX")));
        assertThat(placed.status()).as(placed.body()).isEqualTo(201);

        String link = placed.at("$.accessToken");
        Res followed = api().get("/api/orders/guest/" + link, Auth.NONE);
        assertThat(followed.<String>at("$.status")).isEqualTo("AWAITING_PAYMENT");
        assertThat(followed.<String>at("$.payment.pixCode")).isNotBlank();

        assertThat(api().post("/api/payments/fake/" + placed.at("$.payment.transactionId") + "/pay", Auth.NONE, "").status())
                .isEqualTo(204);
        assertThat(api().get("/api/orders/guest/" + link, Auth.NONE).<String>at("$.status")).isEqualTo("PAID");
    }

    @Test
    void aCardOrderStillSettlesOnTheSpotWithTheSimulatedProvider() {
        Item item = fixtures().product("100.00", 3);
        Customer customer = fixtures().customer();

        long id = fixtures().buyOk(customer, item, 1);

        Res order = api().get("/api/orders/" + id, customer.auth());
        assertThat(order.<String>at("$.status")).isEqualTo("PAID");
        assertThat(order.<String>at("$.payment.method")).isEqualTo("CARD");
        assertThat(order.<String>at("$.payment.cardLast4")).isEqualTo("4242");
        assertThat(historyCount(id, "AWAITING_PAYMENT")).as("no waiting step for an instant payment").isZero();
    }

    @Test
    void aMethodTheProviderDoesNotOfferIsRefusedAndNothingIsReserved() {
        Item item = fixtures().product("100.00", 3);
        Customer customer = fixtures().customer();
        long address = fixtures().address(customer.auth());
        fixtures().addToCart(customer.auth(), item, 1);

        Res res = api().post("/api/orders", customer.auth(), map("addressId", address, "shippingMethod", "ECONOMICO",
                "payment", map("method", "BOLETO")));

        assertThat(res.status()).isEqualTo(400);
        assertThat(fixtures().stock(item)).isEqualTo(3);
    }

    // ---- notifications from the provider ----------------------------------------------------------------

    @Test
    void aSignedSuccessNotificationMarksTheOrderPaid() throws Exception {
        Item item = fixtures().product("100.00", 5);
        PendingOrder pending = pendingPix(item, 1);

        assertThat(signedWebhook("payment_intent.succeeded", pending.reference())).isEqualTo(200);

        assertThat(order(pending).<String>at("$.status")).isEqualTo("PAID");
        assertThat(paymentStatus(pending.id())).isEqualTo("PAID");
    }

    @Test
    void aForgedOrUnsignedNotificationIsRefusedAndChangesNothing() throws Exception {
        Item item = fixtures().product("100.00", 5);
        PendingOrder pending = pendingPix(item, 1);

        assertThat(webhook("payment_intent.succeeded", "evt_" + uid(), pending.reference(), "", "t=1,v1=" + "ab".repeat(32)))
                .as("wrong signature").isEqualTo(400);
        assertThat(webhook("payment_intent.succeeded", "evt_" + uid(), pending.reference(), "", "garbage"))
                .as("malformed header").isEqualTo(400);
        assertThat(mockMvc.perform(post("/api/webhooks/stripe").contentType(MediaType.APPLICATION_JSON)
                .content("{\"id\":\"evt_x\",\"type\":\"payment_intent.succeeded\"}"))
                .andReturn().getResponse().getStatus()).as("no header at all").isEqualTo(400);

        // A genuine signature on one body does not carry over to another.
        String genuine = "{\"id\":\"evt_a\",\"type\":\"payment_intent.canceled\",\"data\":{\"object\":{\"id\":\"other\"}}}";
        String header = signature.header(genuine, Instant.now());
        String tampered = "{\"id\":\"evt_a\",\"type\":\"payment_intent.succeeded\",\"data\":{\"object\":{\"id\":\""
                + pending.reference() + "\"}}}";
        assertThat(mockMvc.perform(post("/api/webhooks/stripe").header("Stripe-Signature", header)
                .contentType(MediaType.APPLICATION_JSON).content(tampered)).andReturn().getResponse().getStatus())
                .as("signature of another body").isEqualTo(400);

        assertThat(order(pending).<String>at("$.status")).isEqualTo("AWAITING_PAYMENT");
    }

    @Test
    void aReplayedNotificationIsAppliedOnlyOnce() throws Exception {
        Item item = fixtures().product("100.00", 5);
        PendingOrder pending = pendingPix(item, 1);
        String eventId = "evt_" + uid();

        assertThat(webhook("payment_intent.succeeded", eventId, pending.reference(), "", null)).isEqualTo(200);
        assertThat(webhook("payment_intent.succeeded", eventId, pending.reference(), "", null))
                .as("Stripe retries until it gets a 2xx: the repeat is acknowledged").isEqualTo(200);

        assertThat(historyCount(pending.id(), "PAID")).isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from payment_events where event_id = ?", Integer.class, eventId))
                .isEqualTo(1);
    }

    @Test
    void aReplayedFailureIsRecordedOnlyOnce() throws Exception {
        // The order stays in the same state after a failure, so only the event log can tell a repeat from a new attempt.
        Item item = fixtures().product("100.00", 5);
        PendingOrder pending = pendingPix(item, 1);
        String eventId = "evt_" + uid();
        String error = ",\"last_payment_error\":{\"message\":\"Your card was declined.\"}";

        webhook("payment_intent.payment_failed", eventId, pending.reference(), error, null);
        webhook("payment_intent.payment_failed", eventId, pending.reference(), error, null);
        assertThat(order(pending).<List<String>>at("$.timeline[*].note"))
                .filteredOn(note -> note != null && note.contains("declined")).hasSize(1);

        webhook("payment_intent.payment_failed", "evt_" + uid(), pending.reference(), error, null);
        assertThat(order(pending).<List<String>>at("$.timeline[*].note"))
                .as("a genuinely new attempt is recorded").filteredOn(note -> note != null && note.contains("declined")).hasSize(2);
    }

    @Test
    void theSameNotificationArrivingTwiceAtTheSameInstantIsAppliedOnce() throws Exception {
        Item item = fixtures().product("100.00", 5);
        PendingOrder pending = pendingPix(item, 1);
        String eventId = "evt_" + uid();

        List<Callable<Integer>> both = List.of(
                () -> webhook("payment_intent.succeeded", eventId, pending.reference(), "", null),
                () -> webhook("payment_intent.succeeded", eventId, pending.reference(), "", null));
        assertThat(Parallel.run(both)).containsExactly(200, 200);

        assertThat(historyCount(pending.id(), "PAID")).isEqualTo(1);
        assertThat(fixtures().orderStatus(pending.id())).isEqualTo("PAID");
    }

    @Test
    void eventsWeDoNotCareAboutAndPaymentsWeDoNotKnowAreAcknowledged() throws Exception {
        assertThat(signedWebhook("charge.succeeded", "ch_whatever")).isEqualTo(200);
        assertThat(signedWebhook("payment_intent.succeeded", "pi_from_another_system")).isEqualTo(200);
    }

    @Test
    void aFailedAttemptIsRecordedAndTheOrderKeepsWaitingForAnotherTry() throws Exception {
        Item item = fixtures().product("100.00", 5);
        PendingOrder pending = pendingPix(item, 1);

        assertThat(webhook("payment_intent.payment_failed", "evt_" + uid(), pending.reference(),
                ",\"last_payment_error\":{\"message\":\"Your card was declined.\"}", null)).isEqualTo(200);

        Res res = order(pending);
        assertThat(res.<String>at("$.status")).isEqualTo("AWAITING_PAYMENT");
        assertThat(res.<String>at("$.payment.failure")).isEqualTo("Your card was declined.");
        assertThat(res.<List<String>>at("$.timeline[*].note")).anyMatch(note -> note.contains("Your card was declined."));
        assertThat(fixtures().stock(item)).as("still reserved").isEqualTo(4);
    }

    @Test
    void aCancelNotificationReleasesTheStock() throws Exception {
        Item item = fixtures().product("100.00", 5);
        PendingOrder pending = pendingPix(item, 2);

        assertThat(signedWebhook("payment_intent.canceled", pending.reference())).isEqualTo(200);

        assertThat(order(pending).<String>at("$.status")).isEqualTo("CANCELED");
        assertThat(paymentStatus(pending.id())).isEqualTo("CANCELED");
        assertThat(fixtures().stock(item)).isEqualTo(5);
        assertLedgerMatchesStock(item);
    }

    // ---- cancelling and expiring an unpaid order --------------------------------------------------------

    @Test
    void theCustomerCanGiveUpOnAnUnpaidOrderAndNoRefundIsMentioned() {
        Item item = fixtures().product("100.00", 5);
        PendingOrder pending = pendingPix(item, 2);

        Res canceled = api().post("/api/orders/" + pending.id() + "/cancel", pending.customer().auth(), "");

        assertThat(canceled.status()).isEqualTo(200);
        assertThat(canceled.<String>at("$.status")).isEqualTo("CANCELED");
        assertThat(canceled.<String>at("$.payment.status")).isEqualTo("CANCELED");
        assertThat(canceled.<List<String>>at("$.timeline[*].note")).noneMatch(note -> note != null && note.contains("Refund"));
        assertThat(fixtures().stock(item)).isEqualTo(5);
        assertLedgerMatchesStock(item);
        verify(emailService, timeout(5000)).send(eq(pending.customer().email()), contains("was canceled"),
                contains("No payment was taken"));
    }

    @Test
    void anAdminCannotMarkAnOrderPaidByHandButCanCancelAnUnpaidOne() {
        Item item = fixtures().product("100.00", 5);
        PendingOrder pending = pendingPix(item, 1);

        assertThat(api().post("/api/admin/orders/" + pending.id() + "/status", fixtures().admin(), map("status", "PAID"))
                .status()).isEqualTo(400);
        assertThat(api().post("/api/admin/orders/" + pending.id() + "/status", fixtures().admin(), map("status", "PROCESSING"))
                .status()).as("cannot ship what is unpaid").isEqualTo(409);
        assertThat(api().post("/api/admin/orders/" + pending.id() + "/status", fixtures().admin(), map("status", "CANCELED"))
                .status()).isEqualTo(200);
        assertThat(fixtures().stock(item)).isEqualTo(5);
    }

    @Test
    void theExpiryJobCancelsOnlyOrdersPastTheirDeadlineAndGivesBackStockAndCoupon() {
        Item item = fixtures().product("100.00", 5);
        String code = "PX" + uid().toUpperCase();
        assertThat(api().post("/api/admin/coupons", fixtures().admin(), map(
                "code", code, "discountType", "PERCENTAGE", "discountValue", 10, "maxUses", 1)).status()).isEqualTo(201);

        Customer customer = fixtures().customer();
        long address = fixtures().address(customer.auth());
        fixtures().addToCart(customer.auth(), item, 2);
        assertThat(api().post("/api/cart/coupon", customer.auth(), map("code", code)).status()).isEqualTo(200);
        Res placed = placePix(customer, address);
        long expiredId = ((Number) placed.at("$.id")).longValue();
        assertThat(fixtures().couponUses(code)).as("the coupon is held by the waiting order").isEqualTo(1);

        PendingOrder stillValid = pendingPix(item, 1);
        expire(expiredId);

        expiryJob.run();

        assertThat(fixtures().orderStatus(expiredId)).isEqualTo("CANCELED");
        assertThat(paymentStatus(expiredId)).isEqualTo("CANCELED");
        assertThat(fixtures().orderStatus(stillValid.id())).as("not yet due").isEqualTo("AWAITING_PAYMENT");
        assertThat(fixtures().stock(item)).as("2 returned, 1 still held").isEqualTo(4);
        assertThat(fixtures().couponUses(code)).as("the single-use coupon is free again").isZero();
        assertLedgerMatchesStock(item);
        assertThat(jdbc.queryForObject("select note from order_status_history where order_id = ? and status = 'CANCELED'",
                String.class, expiredId)).isEqualTo("Payment not received in time");
    }

    @Test
    void runningTheExpiryJobAgainDoesNotReleaseTheStockTwice() {
        Item item = fixtures().product("100.00", 5);
        PendingOrder pending = pendingPix(item, 2);
        expire(pending.id());

        expiryJob.run();
        expiryJob.run();

        assertThat(fixtures().stock(item)).isEqualTo(5);
        assertLedgerMatchesStock(item);
    }

    @Test
    void aPaymentThatArrivesAfterTheDeadlineIsRefundedNotKept() throws Exception {
        Item item = fixtures().product("100.00", 5);
        PendingOrder pending = pendingPix(item, 1);
        expire(pending.id());
        expiryJob.run();
        assertThat(fixtures().orderStatus(pending.id())).isEqualTo("CANCELED");

        assertThat(signedWebhook("payment_intent.succeeded", pending.reference())).isEqualTo(200);

        assertThat(fixtures().orderStatus(pending.id())).as("the order is not revived").isEqualTo("CANCELED");
        assertThat(paymentStatus(pending.id())).isEqualTo("REFUNDED");
        assertThat(fixtures().stock(item)).as("the stock stays released").isEqualTo(5);
        assertThat(order(pending).<List<String>>at("$.timeline[*].note"))
                .anyMatch(note -> note != null && note.contains("Payment arrived after the order was canceled"));
        assertLedgerMatchesStock(item);
    }

    @Test
    void aPaymentAndTheDeadlineAtTheSameInstantEndInOneConsistentState() throws Exception {
        for (int round = 0; round < 6; round++) {
            Item item = fixtures().product("100.00", 3);
            PendingOrder pending = pendingPix(item, 1);
            expire(pending.id());

            List<Callable<Object>> race = List.of(
                    () -> signedWebhook("payment_intent.succeeded", pending.reference()),
                    () -> {
                        expiryJob.run();
                        return 0;
                    });
            Parallel.run(race);

            String status = fixtures().orderStatus(pending.id());
            String payment = paymentStatus(pending.id());
            if (status.equals("PAID")) {
                assertThat(payment).as("round %d", round).isEqualTo("PAID");
                assertThat(fixtures().stock(item)).as("round %d: sold", round).isEqualTo(2);
            } else {
                assertThat(status).as("round %d", round).isEqualTo("CANCELED");
                assertThat(payment).as("round %d: the money came back", round).isEqualTo("REFUNDED");
                assertThat(fixtures().stock(item)).as("round %d: released", round).isEqualTo(3);
            }
            assertLedgerMatchesStock(item);
        }
    }

    @Test
    void theResponseNeverShowsAPaymentSecretOnceThePaymentIsSettled() {
        Item item = fixtures().product("100.00", 3);
        PendingOrder pending = pendingPix(item, 1);
        jdbc.update("update orders set payment_client_secret = 'pi_secret_for_the_browser' where id = ?", pending.id());

        assertThat(order(pending).<String>at("$.payment.clientSecret")).isEqualTo("pi_secret_for_the_browser");

        api().post("/api/payments/fake/" + pending.reference() + "/pay", Auth.NONE, "");

        assertThat(order(pending).isNull("$.payment.clientSecret")).isTrue();
        assertThat(jdbc.queryForObject("select payment_client_secret from orders where id = ?", String.class, pending.id()))
                .as("and it is dropped from the database too").isNull();
    }
}
