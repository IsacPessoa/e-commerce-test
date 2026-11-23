package br.com.ecommerce.backend.it;

import br.com.ecommerce.backend.it.Api.Auth;
import br.com.ecommerce.backend.it.Api.Res;
import br.com.ecommerce.backend.it.Fixtures.Customer;
import br.com.ecommerce.backend.it.Fixtures.Item;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;

import static br.com.ecommerce.backend.it.Api.map;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * What happens when many people act at the same instant. These are the failures that only show up in production:
 * overselling the last unit, using a limited coupon twice, giving stock back twice.
 */
class ConcurrencyIT extends AbstractIT {

    /** A customer with an address and `quantity` of the item already in the cart, ready to pay. */
    private record Buyer(Customer customer, long addressId) {
    }

    private Buyer buyerWithCart(Item item, int quantity, String coupon) {
        Customer customer = fixtures().customer();
        long addressId = fixtures().address(customer.auth());
        assertThat(fixtures().addToCart(customer.auth(), item, quantity).status()).isEqualTo(200);
        if (coupon != null) {
            assertThat(api().post("/api/cart/coupon", customer.auth(), map("code", coupon)).status()).isEqualTo(200);
        }
        return new Buyer(customer, addressId);
    }

    private Callable<Res> pay(Buyer buyer) {
        return () -> api().post("/api/orders", buyer.customer().auth(), map(
                "addressId", buyer.addressId(), "shippingMethod", "ECONOMICO",
                "payment", Fixtures.payment(Fixtures.APPROVED_CARD)));
    }

    private static List<Integer> statuses(List<Res> results) {
        return results.stream().map(Res::status).sorted().toList();
    }

    private void assertLedgerConsistent(Item item) {
        assertThat(fixtures().stock(item)).as("stock is never negative").isGreaterThanOrEqualTo(0);
        assertThat(fixtures().ledgerSum(item)).as("the ledger always adds up to the stock").isEqualTo(fixtures().stock(item));
    }

    @Test
    void theLastUnitIsSoldToExactlyOneOfManyBuyers() throws Exception {
        Item item = fixtures().product("50.00", 1);
        List<Buyer> buyers = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            buyers.add(buyerWithCart(item, 1, null));     // everyone can put it in the cart: it is in stock
        }

        List<Res> results = Parallel.run(buyers.stream().map(this::pay).toList());

        assertThat(statuses(results)).as("one sale, five refusals: %s", results).containsExactly(201, 409, 409, 409, 409, 409);
        assertThat(fixtures().stock(item)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from order_items where product_variation_id = ?", Integer.class,
                item.variationId())).as("only one order exists").isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from stock_movements where product_variation_id = ? and reason = 'SALE'",
                Integer.class, item.variationId())).isEqualTo(1);
        assertLedgerConsistent(item);
    }

    @Test
    void parallelPurchasesNeverLoseAnUpdateToTheStock() throws Exception {
        Item item = fixtures().product("20.00", 20);
        List<Buyer> buyers = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            buyers.add(buyerWithCart(item, 2, null));
        }

        List<Res> results = Parallel.run(buyers.stream().map(this::pay).toList());

        assertThat(statuses(results)).as("10 buyers x 2 units = exactly the stock").containsOnly(201);
        assertThat(fixtures().stock(item)).isZero();
        assertLedgerConsistent(item);
    }

    @Test
    void aCouponWithOneUseLeftWorksForExactlyOneOfTheConcurrentOrders() throws Exception {
        Item item = fixtures().product("100.00", 20);
        String coupon = "RACE" + uid().toUpperCase();
        assertThat(api().post("/api/admin/coupons", fixtures().admin(), map("code", coupon, "discountType", "PERCENTAGE",
                "discountValue", 10, "maxUses", 1)).status()).isEqualTo(201);
        List<Buyer> buyers = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            buyers.add(buyerWithCart(item, 1, coupon));   // all of them could apply it: nobody had used it yet
        }

        List<Res> results = Parallel.run(buyers.stream().map(this::pay).toList());

        assertThat(statuses(results)).as("%s", results).containsExactly(201, 409, 409, 409);
        assertThat(fixtures().couponUses(coupon)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from orders where coupon_code = ?", Integer.class, coupon)).isEqualTo(1);
        // The three refused orders rolled back completely: only the winner's unit left the stock.
        assertThat(fixtures().stock(item)).isEqualTo(19);
        assertLedgerConsistent(item);
    }

    @Test
    void cancelingTheSameOrderTwiceAtOnceRestoresEverythingOnlyOnce() throws Exception {
        Item item = fixtures().product("100.00", 5);
        String coupon = "CNL" + uid().toUpperCase();
        api().post("/api/admin/coupons", fixtures().admin(), map("code", coupon, "discountType", "PERCENTAGE",
                "discountValue", 10, "maxUses", 5));
        Buyer buyer = buyerWithCart(item, 2, coupon);
        long orderId = ((Number) pay(buyer).call().at("$.id")).longValue();
        assertThat(fixtures().stock(item)).isEqualTo(3);
        assertThat(fixtures().couponUses(coupon)).isEqualTo(1);

        Callable<Res> byCustomer = () -> api().post("/api/orders/" + orderId + "/cancel", buyer.customer().auth(), "");
        Callable<Res> byAdmin = () -> api().post("/api/admin/orders/" + orderId + "/status", fixtures().admin(),
                map("status", "CANCELED"));
        List<Res> results = Parallel.run(List.of(byCustomer, byAdmin, byCustomer, byAdmin));

        assertThat(statuses(results)).as("%s", results).containsExactly(200, 409, 409, 409);
        assertThat(fixtures().orderStatus(orderId)).isEqualTo("CANCELED");
        assertThat(fixtures().stock(item)).as("given back once, not four times").isEqualTo(5);
        assertThat(fixtures().couponUses(coupon)).isZero();
        assertThat(jdbc.queryForObject("select count(*) from stock_movements where order_id = ? and reason = 'CANCELLATION'",
                Integer.class, orderId)).isEqualTo(1);
        assertThat(jdbc.queryForObject("select count(*) from order_status_history where order_id = ? and status = 'CANCELED'",
                Integer.class, orderId)).isEqualTo(1);
        assertLedgerConsistent(item);
    }

    @Test
    void theCustomerCancelingWhileTheAdminAdvancesEndsInAConsistentState() throws Exception {
        for (int round = 0; round < 4; round++) {
            Item item = fixtures().product("100.00", 3);
            Buyer buyer = buyerWithCart(item, 1, null);
            long orderId = ((Number) pay(buyer).call().at("$.id")).longValue();

            List<Res> results = Parallel.run(List.of(
                    () -> api().post("/api/orders/" + orderId + "/cancel", buyer.customer().auth(), ""),
                    () -> api().post("/api/admin/orders/" + orderId + "/status", fixtures().admin(),
                            map("status", "PROCESSING"))));

            assertThat(results).extracting(Res::status).as("round %d: %s", round, results)
                    .allMatch(status -> status == 200 || status == 409);
            // Whatever the order of arrival, the customer's cancellation is valid in PAID and PROCESSING.
            assertThat(fixtures().orderStatus(orderId)).as("round %d", round).isEqualTo("CANCELED");
            assertThat(fixtures().stock(item)).isEqualTo(3);
            assertLedgerConsistent(item);
        }
    }

    @Test
    void theAdminAdvancingTheSameOrderTwiceAtOnceDoesItOnce() throws Exception {
        Item item = fixtures().product("100.00", 3);
        Buyer buyer = buyerWithCart(item, 1, null);
        long orderId = ((Number) pay(buyer).call().at("$.id")).longValue();
        Callable<Res> advance = () -> api().post("/api/admin/orders/" + orderId + "/status", fixtures().admin(),
                map("status", "PROCESSING"));

        List<Res> results = Parallel.run(List.of(advance, advance, advance));

        assertThat(statuses(results)).containsExactly(200, 409, 409);
        assertThat(jdbc.queryForObject("select count(*) from order_status_history where order_id = ? and status = 'PROCESSING'",
                Integer.class, orderId)).as("one timeline entry, one e-mail").isEqualTo(1);
    }

    @Test
    void addingTheSameItemTwiceAtOnceNeverCrashesAndNeverDuplicatesTheLine() throws Exception {
        Item item = fixtures().product("20.00", 10);
        for (int round = 0; round < 4; round++) {
            Customer customer = fixtures().customer();
            Callable<Res> add = () -> fixtures().addToCart(customer.auth(), item, 1);

            List<Res> results = Parallel.run(List.of(add, add, add));

            assertThat(results).extracting(Res::status).as("round %d: %s", round, results)
                    .allMatch(status -> status == 200 || status == 409);        // never a 500
            Res cart = api().get("/api/cart", customer.auth());
            assertThat(cart.<List<Object>>at("$.items")).as("a single line for the item").hasSize(1);
            assertThat(cart.<Integer>at("$.items[0].quantity")).isBetween(1, 3);
        }
    }

    @Test
    void manyVisitorsBuyingTheLastUnitsOfTheSameProductNeverOversell() throws Exception {
        Item item = fixtures().product("30.00", 3);
        List<Callable<Res>> attempts = new ArrayList<>();
        for (int i = 0; i < 6; i++) {
            String cartToken = "v" + java.util.UUID.randomUUID().toString().replace("-", "") + "x";
            assertThat(fixtures().addToCart(Auth.guest(cartToken), item, 1).status()).isEqualTo(200);
            attempts.add(() -> api().post("/api/orders", Auth.guest(cartToken), map(
                    "address", Fixtures.addressBody("SP"), "guest", map("name", "V", "email", "v-" + uid() + "@teste.local"),
                    "shippingMethod", "ECONOMICO", "payment", Fixtures.payment(Fixtures.APPROVED_CARD))));
        }

        List<Res> results = Parallel.run(attempts);

        assertThat(statuses(results)).as("%s", results).containsExactly(201, 201, 201, 409, 409, 409);
        assertThat(fixtures().stock(item)).isZero();
        assertLedgerConsistent(item);
    }
}
