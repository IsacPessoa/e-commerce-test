package br.com.ecommerce.backend.dto;

import br.com.ecommerce.backend.entity.ProductVariation;
import br.com.ecommerce.backend.service.Pricing;

import java.math.BigDecimal;

public record ProductVariationResponse(
        Long id,
        String sku,
        String size,
        String color,
        /** The list (normal) price: what the admin edits. */
        BigDecimal price,
        Integer stockQuantity,
        Boolean active,
        /** Price with the running promotion, or null when none applies. What the customer pays. */
        BigDecimal salePrice
) {

    public static ProductVariationResponse from(ProductVariation v, Pricing pricing) {
        Pricing.Price price = pricing.priceOf(v);
        return new ProductVariationResponse(
                v.getId(), v.getSku(), v.getSize(), v.getColor(), v.getPrice(), v.getStockQuantity(), v.getActive(),
                price.onSale() ? price.sale() : null);
    }
}
