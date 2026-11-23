package br.com.ecommerce.backend.service;

import br.com.ecommerce.backend.entity.Product;
import br.com.ecommerce.backend.entity.ProductVariation;
import br.com.ecommerce.backend.entity.Promotion;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;

/**
 * The prices in force at one instant: built once per request from the promotions that are running, and used
 * everywhere a price is shown or charged, so a cart, a checkout summary and an order can never disagree.
 * When several promotions cover the same product the biggest discount wins (they do not stack).
 */
public final class Pricing {

    /** What one variation costs right now. {@code promotion} is null when nothing applies (sale == list). */
    public record Price(BigDecimal list, BigDecimal sale, Promotion promotion) {

        public boolean onSale() {
            return promotion != null;
        }
    }

    private final List<Promotion> running;

    public Pricing(Collection<Promotion> running) {
        this.running = List.copyOf(running);
    }

    public Price priceOf(ProductVariation variation) {
        BigDecimal list = variation.getPrice();
        Promotion best = promotionFor(variation.getProduct());
        return best == null ? new Price(list, list, null) : new Price(list, best.apply(list), best);
    }

    public BigDecimal unitPrice(ProductVariation variation) {
        return priceOf(variation).sale();
    }

    /** The promotion that discounts this product the most, or null. */
    public Promotion promotionFor(Product product) {
        return running.stream()
                .filter(p -> p.covers(product))
                .max(Comparator.comparing(Promotion::getDiscountPercent)
                        // Same percentage: the one ending first, so the countdown shown is the earliest deadline.
                        .thenComparing(Comparator.comparing(
                                (Promotion p) -> p.getEndsAt() == null ? java.time.LocalDateTime.MAX : p.getEndsAt())
                                .reversed()))
                .orElse(null);
    }
}
