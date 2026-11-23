package br.com.ecommerce.backend.it;

import br.com.ecommerce.backend.it.Api.Auth;
import br.com.ecommerce.backend.it.Api.Res;
import org.springframework.jdbc.core.JdbcTemplate;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static br.com.ecommerce.backend.it.Api.map;
import static org.assertj.core.api.Assertions.assertThat;

/** Builders for the data the tests need. Every call creates fresh, uniquely named records. */
public final class Fixtures {

    public static final String PASSWORD = "senha-de-teste-123";
    public static final String APPROVED_CARD = "4242424242424242";
    public static final String DECLINED_CARD = "4000000000000002";

    public record Customer(String email, String name, Auth auth) {
    }

    /** A product with a single variation. */
    public record Item(long productId, long variationId, String sku, String name) {
    }

    private final Api api;
    private final JdbcTemplate jdbc;
    private Auth admin;

    Fixtures(Api api, JdbcTemplate jdbc) {
        this.api = api;
        this.jdbc = jdbc;
    }

    public static String uid() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    public Auth admin() {
        if (admin == null) {
            Res login = api.post("/api/auth/login", Auth.NONE, map("email", "admin@shop.local", "password", "admin12345"));
            assertThat(login.status()).isEqualTo(200);
            admin = Auth.user(login.at("$.token"));
        }
        return admin;
    }

    public Customer customer() {
        String id = uid();
        String email = "cliente-" + id + "@teste.local";
        String name = "Cliente " + id;
        Res register = api.post("/api/auth/register", Auth.NONE, map("name", name, "email", email, "password", PASSWORD));
        assertThat(register.status()).isEqualTo(201);
        return new Customer(email, name, login(email, PASSWORD));
    }

    public Auth login(String email, String password) {
        Res login = api.post("/api/auth/login", Auth.NONE, map("email", email, "password", password));
        assertThat(login.status()).as("login of %s", email).isEqualTo(200);
        return Auth.user(login.at("$.token"));
    }

    public Item product(String price, int stock) {
        return product("Categoria-" + uid(), price, stock);
    }

    public Item product(String category, String price, int stock) {
        String id = uid();
        String sku = "IT-" + id.toUpperCase();
        String name = "Produto " + id;
        Res created = api.post("/api/admin/products", admin(), map(
                "name", name, "category", category, "basePrice", new BigDecimal(price),
                "variations", List.of(map("sku", sku.toLowerCase(), "size", "M", "color", "Azul",
                        "price", new BigDecimal(price), "stockQuantity", stock))));
        assertThat(created.status()).as("create product: %s", created.body()).isEqualTo(201);
        return new Item(((Number) created.at("$.id")).longValue(),
                ((Number) created.at("$.variations[0].id")).longValue(), sku, name);
    }

    public long address(Auth auth) {
        Res created = api.post("/api/addresses", auth, addressBody("SP"));
        assertThat(created.status()).isEqualTo(201);
        return ((Number) created.at("$.id")).longValue();
    }

    public static Map<String, Object> addressBody(String state) {
        return map("recipient", "Destinatário Teste", "cep", "01310100", "street", "Avenida Paulista", "number", "1000",
                "neighborhood", "Bela Vista", "city", "São Paulo", "state", state);
    }

    public static Map<String, Object> payment(String card) {
        return map("cardHolder", "TESTE", "cardNumber", card, "expiry", "12/99", "cvv", "123");
    }

    public Res addToCart(Auth auth, Item item, int quantity) {
        return api.post("/api/cart/items", auth, map("productVariationId", item.variationId(), "quantity", quantity));
    }

    /** Puts one unit of the item in the cart and pays with the approved test card. */
    public Res buy(Auth auth, long addressId, Item item, int quantity) {
        Res added = addToCart(auth, item, quantity);
        assertThat(added.status()).as("add to cart: %s", added.body()).isEqualTo(200);
        return api.post("/api/orders", auth, map("addressId", addressId, "shippingMethod", "ECONOMICO",
                "payment", payment(APPROVED_CARD)));
    }

    public long buyOk(Customer customer, Item item, int quantity) {
        Res order = buy(customer.auth(), address(customer.auth()), item, quantity);
        assertThat(order.status()).as("place order: %s", order.body()).isEqualTo(201);
        return ((Number) order.at("$.id")).longValue();
    }

    public int stock(Item item) {
        return jdbc.queryForObject("select stock_quantity from product_variations where id = ?", Integer.class,
                item.variationId());
    }

    public int ledgerSum(Item item) {
        Integer sum = jdbc.queryForObject(
                "select coalesce(sum(delta), 0) from stock_movements where product_variation_id = ?", Integer.class,
                item.variationId());
        return sum;
    }

    public int couponUses(String code) {
        return jdbc.queryForObject("select used_count from coupons where code = ?", Integer.class, code);
    }

    public String orderStatus(long orderId) {
        return jdbc.queryForObject("select status from orders where id = ?", String.class, orderId);
    }
}
