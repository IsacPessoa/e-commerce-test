package br.com.ecommerce.backend.dto;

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
}
