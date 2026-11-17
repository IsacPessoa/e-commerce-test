package br.com.ecommerce.backend.dto;

import br.com.ecommerce.backend.entity.CartItem;
import br.com.ecommerce.backend.entity.ProductVariation;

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

    public static CartItemResponse from(CartItem item) {
        ProductVariation variation = item.getProductVariation();

        return new CartItemResponse(
                item.getId(),
                variation.getId(),
                variation.getProduct().getName(),
                variation.getSku(),
                variation.getSize(),
                variation.getColor(),
                variation.getPrice(),
                item.getQuantity(),
                variation.getPrice().multiply(BigDecimal.valueOf(item.getQuantity())));
    }
}
