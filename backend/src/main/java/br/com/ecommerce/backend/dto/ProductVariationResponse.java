package br.com.ecommerce.backend.dto;

import br.com.ecommerce.backend.entity.ProductVariation;

import java.math.BigDecimal;

public record ProductVariationResponse(
        Long id,
        String sku,
        String size,
        String color,
        BigDecimal price,
        Integer stockQuantity,
        Boolean active
) {

    public static ProductVariationResponse from(ProductVariation v) {
        return new ProductVariationResponse(
                v.getId(), v.getSku(), v.getSize(), v.getColor(), v.getPrice(), v.getStockQuantity(), v.getActive());
    }
}
