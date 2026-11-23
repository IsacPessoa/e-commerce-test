package br.com.ecommerce.backend.it;

import br.com.ecommerce.backend.it.Api.Auth;
import br.com.ecommerce.backend.it.Api.Res;
import br.com.ecommerce.backend.it.Fixtures.Item;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static br.com.ecommerce.backend.it.Api.map;
import static org.assertj.core.api.Assertions.assertThat;

class CatalogAndStockIT extends AbstractIT {

    private Res movement(Item item, String reason, int delta) {
        return api().post("/api/admin/variations/" + item.variationId() + "/stock-movements", fixtures().admin(),
                map("reason", reason, "delta", delta, "note", "teste"));
    }

    @Test
    void skuIsStoredInUpperCaseAndTheProductAppearsInTheStore() {
        Item item = fixtures().product("100.00", 5);

        assertThat(jdbc.queryForObject("select sku from product_variations where id = ?", String.class, item.variationId()))
                .isEqualTo(item.sku());
        Res list = api().get("/api/products", Auth.NONE);
        assertThat(list.<List<Integer>>at("$[?(@.id==" + item.productId() + ")].id")).hasSize(1);
    }

    @Test
    void duplicateSkuIsRefusedEvenWithAnotherCaseAndCreatesNothing() {
        Item item = fixtures().product("50.00", 1);
        String name = "Outro " + uid();

        Res duplicate = api().post("/api/admin/products", fixtures().admin(), map(
                "name", name, "category", "X", "basePrice", 10,
                "variations", List.of(map("sku", item.sku().toLowerCase(), "price", 10, "stockQuantity", 1))));

        assertThat(duplicate.status()).isEqualTo(409);
        assertThat(jdbc.queryForObject("select count(*) from products where name = ?", Integer.class, name)).isZero();
    }

    @Test
    void twoVariationsWithTheSameSkuInOneRequestAreRefused() {
        String sku = "REP-" + uid();

        Res res = api().post("/api/admin/products", fixtures().admin(), map(
                "name", "Repetido " + uid(), "category", "X", "basePrice", 10,
                "variations", List.of(
                        map("sku", sku, "price", 10, "stockQuantity", 1),
                        map("sku", sku.toLowerCase(), "price", 10, "stockQuantity", 1))));

        assertThat(res.status()).isEqualTo(409);
    }

    @Test
    void invalidProductDataIsRefused() {
        Auth admin = fixtures().admin();

        assertThat(api().post("/api/admin/products", admin, map("name", "", "category", "X", "basePrice", 10,
                "variations", List.of(map("sku", "A-" + uid(), "price", 10, "stockQuantity", 1)))).status()).isEqualTo(400);
        assertThat(api().post("/api/admin/products", admin, map("name", "P" + uid(), "category", "X", "basePrice", 0,
                "variations", List.of(map("sku", "B-" + uid(), "price", 10, "stockQuantity", 1)))).status()).isEqualTo(400);
        assertThat(api().post("/api/admin/products", admin, map("name", "P" + uid(), "category", "X", "basePrice", 10,
                "variations", List.of())).status()).as("a product needs at least one variation").isEqualTo(400);
        assertThat(api().post("/api/admin/products", admin, map("name", "P" + uid(), "category", "X", "basePrice", 10,
                "variations", List.of(map("sku", "C-" + uid(), "price", 10, "stockQuantity", -1)))).status())
                .as("negative stock").isEqualTo(400);
    }

    @Test
    void inactiveProductsAndVariationsAreHiddenFromTheStoreButKeptForTheAdmin() {
        Item item = fixtures().product("80.00", 5);
        Auth admin = fixtures().admin();

        assertThat(api().patch("/api/admin/products/" + item.productId() + "/active", admin, map("active", false)).status())
                .isEqualTo(200);

        assertThat(api().get("/api/products", Auth.NONE).<List<Integer>>at("$[?(@.id==" + item.productId() + ")].id"))
                .isEmpty();
        assertThat(api().get("/api/products/" + item.productId(), Auth.NONE).status()).isEqualTo(404);
        assertThat(api().get("/api/admin/products/" + item.productId(), admin).status()).isEqualTo(200);
        // And nobody can put it in a cart.
        assertThat(fixtures().addToCart(Auth.guest("g".repeat(43)), item, 1).status()).isEqualTo(404);
    }

    @Test
    void theLedgerAlwaysAddsUpToTheStock() {
        Item item = fixtures().product("30.00", 10);       // INITIAL +10

        assertThat(movement(item, "RESTOCK", 5).status()).isEqualTo(201);       // 15
        assertThat(movement(item, "LOSS", -3).status()).isEqualTo(201);         // 12
        assertThat(movement(item, "CORRECTION", -2).status()).isEqualTo(201);   // 10
        assertThat(movement(item, "CORRECTION", 4).status()).isEqualTo(201);    // 14

        assertThat(fixtures().stock(item)).isEqualTo(14);
        assertThat(fixtures().ledgerSum(item)).isEqualTo(14);
        Res history = api().get("/api/admin/variations/" + item.variationId() + "/stock-movements", fixtures().admin());
        assertThat(history.<List<Object>>at("$")).hasSize(5);
        assertThat(history.<String>at("$[0].reason")).isEqualTo("CORRECTION");       // newest first
        assertThat(history.<Integer>at("$[0].balanceAfter")).isEqualTo(14);
        assertThat(history.<String>at("$[0].actor")).isEqualTo("admin@shop.local");
    }

    @Test
    void stockCanNeverGoNegative() {
        Item item = fixtures().product("30.00", 4);

        assertThat(movement(item, "LOSS", -5).status()).isEqualTo(409);
        assertThat(movement(item, "CORRECTION", -5).status()).isEqualTo(409);

        assertThat(fixtures().stock(item)).isEqualTo(4);
        assertThat(fixtures().ledgerSum(item)).isEqualTo(4);
        // The refused attempts leave no trace in the history either.
        assertThat(jdbc.queryForObject("select count(*) from stock_movements where product_variation_id = ?",
                Integer.class, item.variationId())).isEqualTo(1);
    }

    @Test
    void movementsWithTheWrongSignOrAReservedReasonAreRefused() {
        Item item = fixtures().product("30.00", 4);

        assertThat(movement(item, "RESTOCK", -1).status()).as("restock must add").isEqualTo(400);
        assertThat(movement(item, "LOSS", 1).status()).as("loss must subtract").isEqualTo(400);
        assertThat(movement(item, "CORRECTION", 0).status()).as("zero changes nothing").isEqualTo(400);
        assertThat(movement(item, "SALE", -1).status()).as("sales come from orders only").isEqualTo(400);
        assertThat(movement(item, "CANCELLATION", 1).status()).isEqualTo(400);
        assertThat(movement(item, "INITIAL", 1).status()).isEqualTo(400);
        assertThat(movement(item, "NADA", 1).status()).isEqualTo(400);

        assertThat(fixtures().stock(item)).isEqualTo(4);
    }

    @Test
    void editingAVariationValidatesThePriceAndTheSku() {
        Item first = fixtures().product("30.00", 1);
        Item second = fixtures().product("40.00", 1);
        Auth admin = fixtures().admin();
        String url = "/api/admin/variations/" + second.variationId();

        assertThat(api().put(url, admin, map("sku", first.sku(), "price", 40)).status()).as("taken sku").isEqualTo(409);
        assertThat(api().put(url, admin, map("sku", second.sku(), "price", 0)).status()).isEqualTo(400);
        Res ok = api().put(url, admin, map("sku", second.sku().toLowerCase(), "size", "G", "price", new BigDecimal("45.50")));

        assertThat(ok.status()).isEqualTo(200);
        assertThat(ok.money("$.price")).isEqualByComparingTo("45.50");
        assertThat(ok.<String>at("$.sku")).isEqualTo(second.sku());
        // Stock is not editable here: only through movements.
        assertThat(fixtures().stock(second)).isEqualTo(1);
    }
}
