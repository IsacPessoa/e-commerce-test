package br.com.ecommerce.backend.service;

import br.com.ecommerce.backend.entity.Product;
import br.com.ecommerce.backend.entity.ProductVariation;
import br.com.ecommerce.backend.entity.Promotion;
import br.com.ecommerce.backend.entity.PromotionStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PricingTest {

    private static Product product(long id, String category) {
        Product p = new Product();
        p.setId(id);
        p.setCategory(category);
        return p;
    }

    private static ProductVariation variation(Product product, String price) {
        ProductVariation v = new ProductVariation();
        v.setProduct(product);
        v.setPrice(new BigDecimal(price));
        return v;
    }

    private static Promotion promo(String name, String percent, Product... products) {
        Promotion p = new Promotion();
        p.setName(name);
        p.setDiscountPercent(new BigDecimal(percent));
        p.setActive(true);
        p.getProducts().addAll(List.of(products));
        return p;
    }

    @Test
    void withoutAPromotionTheSalePriceIsTheListPrice() {
        Pricing pricing = new Pricing(List.of());
        Pricing.Price price = pricing.priceOf(variation(product(1, "Vestuário"), "99.90"));

        assertThat(price.onSale()).isFalse();
        assertThat(price.sale()).isEqualByComparingTo("99.90");
        assertThat(price.list()).isEqualByComparingTo("99.90");
    }

    @Test
    void appliesThePercentageToTheCent() {
        Product p = product(1, null);
        Pricing pricing = new Pricing(List.of(promo("P", "20", p)));

        assertThat(pricing.unitPrice(variation(p, "100.00"))).isEqualByComparingTo("80.00");
        assertThat(pricing.unitPrice(variation(p, "59.90"))).isEqualByComparingTo("47.92");
    }

    @Test
    void roundsHalfUp() {
        Product p = product(1, null);
        // 99.90 * 0.85 = 84.915 -> 84.92
        assertThat(new Pricing(List.of(promo("P", "15", p))).unitPrice(variation(p, "99.90")))
                .isEqualByComparingTo("84.92");
        // 100 * 0.6667 = 66.67
        assertThat(new Pricing(List.of(promo("P", "33.33", p))).unitPrice(variation(p, "100.00")))
                .isEqualByComparingTo("66.67");
    }

    @Test
    void neverGoesBelowOneCentNorAboveTheListPrice() {
        Product p = product(1, null);
        assertThat(new Pricing(List.of(promo("P", "90", p))).unitPrice(variation(p, "0.05")))
                .isEqualByComparingTo("0.01");
        assertThat(new Pricing(List.of(promo("P", "10", p))).unitPrice(variation(p, "0.01")))
                .isEqualByComparingTo("0.01");
    }

    @Test
    void coversByProductIdOrByCategoryIgnoringCaseAndSpaces() {
        Product picked = product(1, "Calçados");
        Product sameCategory = product(2, " vestuário ");
        Product other = product(3, "Acessórios");
        Promotion byCategory = promo("Cat", "10");
        byCategory.setCategory("Vestuário");
        Promotion byProduct = promo("Prod", "30", picked);

        Pricing pricing = new Pricing(List.of(byCategory, byProduct));

        assertThat(pricing.promotionFor(picked)).isSameAs(byProduct);
        assertThat(pricing.promotionFor(sameCategory)).isSameAs(byCategory);
        assertThat(pricing.promotionFor(other)).isNull();
    }

    @Test
    void theBiggestDiscountWinsAndPromotionsDoNotStack() {
        Product p = product(1, null);
        Pricing pricing = new Pricing(List.of(promo("Small", "10", p), promo("Big", "25", p), promo("Mid", "15", p)));

        assertThat(pricing.promotionFor(p).getName()).isEqualTo("Big");
        // 100 * 0.75, not 100 * 0.9 * 0.75 ...
        assertThat(pricing.unitPrice(variation(p, "100.00"))).isEqualByComparingTo("75.00");
    }

    @Test
    void onATieTheOneEndingFirstIsShown() {
        Product p = product(1, null);
        Promotion later = promo("Later", "20", p);
        later.setEndsAt(LocalDateTime.now().plusDays(10));
        Promotion sooner = promo("Sooner", "20", p);
        sooner.setEndsAt(LocalDateTime.now().plusDays(2));
        Promotion open = promo("Open", "20", p);

        assertThat(new Pricing(List.of(later, open, sooner)).promotionFor(p).getName()).isEqualTo("Sooner");
    }

    @Test
    void statusFollowsTheActiveFlagAndThePeriod() {
        LocalDateTime now = LocalDateTime.of(2026, 11, 23, 12, 0);
        Promotion p = promo("P", "10");

        assertThat(p.status(now)).isEqualTo(PromotionStatus.ACTIVE);

        p.setStartsAt(now.plusHours(1));
        assertThat(p.status(now)).isEqualTo(PromotionStatus.SCHEDULED);

        p.setStartsAt(now.minusDays(1));
        p.setEndsAt(now);                       // the end instant itself is already over
        assertThat(p.status(now)).isEqualTo(PromotionStatus.ENDED);
        p.setEndsAt(now.plusSeconds(1));
        assertThat(p.status(now)).isEqualTo(PromotionStatus.ACTIVE);

        p.setActive(false);                     // switched off beats every date
        assertThat(p.status(now)).isEqualTo(PromotionStatus.INACTIVE);
    }
}
