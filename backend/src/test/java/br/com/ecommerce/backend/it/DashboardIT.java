package br.com.ecommerce.backend.it;

import br.com.ecommerce.backend.it.Api.Auth;
import br.com.ecommerce.backend.it.Api.Res;
import br.com.ecommerce.backend.it.Fixtures.Customer;
import br.com.ecommerce.backend.it.Fixtures.Item;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import static br.com.ecommerce.backend.it.Api.map;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * The database is shared with the other tests, so every number is checked as a difference: the dashboard before and
 * after this test creates its own orders.
 */
class DashboardIT extends AbstractIT {

    private Res dashboard(String query) {
        Res res = api().get("/api/admin/dashboard" + query, fixtures().admin());
        assertThat(res.status()).isEqualTo(200);
        return res;
    }

    private BigDecimal diff(Res after, Res before, String path) {
        return after.money(path).subtract(before.money(path));
    }

    private void backdate(long orderId, int days) {
        jdbc.update("update orders set created_at = created_at - make_interval(days => ?) where id = ?", days, orderId);
    }

    @Test
    void onlyAdminsSeeTheDashboardAndParametersAreValidated() {
        assertThat(api().get("/api/admin/dashboard", Auth.NONE).status()).isEqualTo(401);
        assertThat(api().get("/api/admin/dashboard", fixtures().customer().auth()).status()).isEqualTo(403);
        for (String bad : List.of("?days=0", "?days=366", "?days=abc", "?lowStock=-1", "?lowStock=1001")) {
            assertThat(api().get("/api/admin/dashboard" + bad, fixtures().admin()).status()).as(bad).isEqualTo(400);
        }
        assertThat(dashboard("").<Integer>at("$.days")).isEqualTo(30);
        assertThat(dashboard("?days=7").<List<Object>>at("$.daily")).hasSize(7);
        assertThat(dashboard("").<String>first("$.daily[-1:].date")).as("the last day is today").isEqualTo(LocalDate.now().toString());
    }

    @Test
    void salesCountEveryNonCanceledOrderInThePeriodAndTheDailySeriesAddsUp() {
        Res before = dashboard("?days=30");
        Item item = fixtures().product("100.00", 20);
        Customer customer = fixtures().customer();

        long today = fixtures().buyOk(customer, item, 1);                  // 100 + 15 shipping = 115, today
        long canceled = fixtures().buyOk(customer, item, 1);               // counted by nobody once canceled
        api().post("/api/orders/" + canceled + "/cancel", customer.auth(), "");
        long threeDaysAgo = fixtures().buyOk(customer, item, 2);           // 200 + 15 = 215
        backdate(threeDaysAgo, 3);
        long previousPeriod = fixtures().buyOk(customer, item, 1);         // 115, 40 days ago: the comparison period
        backdate(previousPeriod, 40);
        long ancient = fixtures().buyOk(customer, item, 1);                // 100 days ago: outside both
        backdate(ancient, 100);

        Res after = dashboard("?days=30");

        assertThat(diff(after, before, "$.sales.revenue")).as("115 + 215").isEqualByComparingTo("330.00");
        assertThat(diff(after, before, "$.sales.orders")).isEqualByComparingTo("2");
        assertThat(diff(after, before, "$.sales.previousRevenue")).isEqualByComparingTo("115.00");
        assertThat(diff(after, before, "$.sales.previousOrders")).isEqualByComparingTo("1");
        assertThat(diff(after, before, "$.today.revenue")).isEqualByComparingTo("115.00");
        assertThat(diff(after, before, "$.today.orders")).isEqualByComparingTo("1");
        assertThat(diff(after, before, "$.canceledOrders")).isEqualByComparingTo("1");
        assertThat(after.<Integer>at("$.daily.length()")).isEqualTo(30);
        BigDecimal sumOfDays = after.<List<Object>>at("$.daily[*].revenue").stream()
                .map(v -> new BigDecimal(v.toString())).reduce(BigDecimal.ZERO, BigDecimal::add);
        assertThat(sumOfDays).as("the chart adds up to the period total").isEqualByComparingTo(after.money("$.sales.revenue"));
        String threeDays = LocalDate.now().minusDays(3).toString();
        assertThat(new BigDecimal(after.<List<Object>>at("$.daily[?(@.date=='" + threeDays + "')].revenue").get(0).toString())
                .subtract(new BigDecimal(before.<List<Object>>at("$.daily[?(@.date=='" + threeDays + "')].revenue").get(0).toString())))
                .isEqualByComparingTo("215.00");
    }

    @Test
    void whatNeedsAttentionIsCountedByStatusAndAge() {
        Res before = dashboard("");
        Item item = fixtures().product("100.00", 20);
        Customer customer = fixtures().customer();
        long fresh = fixtures().buyOk(customer, item, 1);
        long stuck = fixtures().buyOk(customer, item, 1);
        backdate(stuck, 3);                                                // paid 3 days ago and nobody touched it
        long preparing = fixtures().buyOk(customer, item, 1);
        api().post("/api/admin/orders/" + preparing + "/status", fixtures().admin(), map("status", "PROCESSING"));

        Res after = dashboard("");

        assertThat(diff(after, before, "$.pending.toProcess")).as("PAID: fresh + stuck").isEqualByComparingTo("2");
        assertThat(diff(after, before, "$.pending.toShip")).as("PROCESSING").isEqualByComparingTo("1");
        assertThat(diff(after, before, "$.pending.stalled")).as("older than 48h").isEqualByComparingTo("1");
        assertThat(fresh).isNotEqualTo(stuck);
    }

    @Test
    void guestOrdersCountAndAreMarkedInTheRecentList() {
        Res before = dashboard("");
        Item item = fixtures().product("100.00", 5);
        String token = "g" + java.util.UUID.randomUUID().toString().replace("-", "") + "x";
        fixtures().addToCart(Auth.guest(token), item, 1);
        Res placed = api().post("/api/orders", Auth.guest(token), map("address", Fixtures.addressBody("SP"),
                "guest", map("name", "Visitante", "email", "v-" + uid() + "@teste.local"), "shippingMethod", "ECONOMICO",
                "payment", Fixtures.payment(Fixtures.APPROVED_CARD)));
        long id = ((Number) placed.at("$.id")).longValue();

        Res after = dashboard("");

        assertThat(diff(after, before, "$.sales.revenue")).isEqualByComparingTo("115.00");
        assertThat(after.<List<Object>>at("$.recentOrders").size()).isLessThanOrEqualTo(6);
        assertThat(after.<List<Boolean>>at("$.recentOrders[?(@.id==" + id + ")].guest")).containsExactly(true);
    }

    @Test
    void lowStockCountsOnlyWhatIsOnSaleAndTheListIsSortedAndCapped() {
        // Other tests leave many low-stock variations behind, and the list shows only the 10 lowest, so this checks
        // the total (a difference), not whether one particular item made it into the visible rows.
        Res before1 = dashboard("?lowStock=1");
        Res before0 = dashboard("?lowStock=0");
        Item scarce = fixtures().product("100.00", 4);
        fixtures().buyOk(fixtures().customer(), scarce, 3);                 // 3 sold, 1 left

        Res after1 = dashboard("?lowStock=1");
        assertThat(diff(after1, before1, "$.lowStock.total")).as("1 unit <= threshold 1").isEqualByComparingTo("1");
        assertThat(diff(dashboard("?lowStock=0"), before0, "$.lowStock.total")).as("1 unit > threshold 0").isZero();
        assertThat(after1.<List<Integer>>at("$.lowStock.items[*].stock")).isSorted();
        assertThat(after1.<List<Object>>at("$.lowStock.items").size()).isLessThanOrEqualTo(10);

        api().patch("/api/admin/variations/" + scarce.variationId() + "/active", fixtures().admin(), map("active", false));
        assertThat(diff(dashboard("?lowStock=1"), before1, "$.lowStock.total"))
                .as("a hidden variation needs no restock alert").isZero();
    }

    @Test
    void topProductsAreSortedByUnitsAndCappedAtFive() {
        Item item = fixtures().product("100.00", 9);
        fixtures().buyOk(fixtures().customer(), item, 2);

        Res res = dashboard("");

        List<Integer> units = res.at("$.topProducts[*].units");
        assertThat(units).isSortedAccordingTo(java.util.Comparator.reverseOrder());
        assertThat(units.size()).isLessThanOrEqualTo(5);
        assertThat(res.<Integer>at("$.topProducts.length()")).isEqualTo(units.size());
    }
}
