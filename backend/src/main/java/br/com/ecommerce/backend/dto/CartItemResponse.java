package br.com.ecommerce.backend.dto;

import java.math.BigDecimal;

public record CartItemResponse(
        Long id,
        Long productVariationId,
        String productName,
        String sku,
        String size,
        String color,
        BigDecimal unitPrice,
        Integer quantity,
        BigDecimal subtotal
) {
}
