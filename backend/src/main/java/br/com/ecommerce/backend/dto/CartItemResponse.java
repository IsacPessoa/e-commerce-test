package br.com.ecommerce.backend.dto;

import br.com.ecommerce.backend.entity.CartItem;
import br.com.ecommerce.backend.entity.ProductVariation;
import br.com.ecommerce.backend.service.Pricing;

import java.math.BigDecimal;

public record CartItemResponse(
        Long id,
        Long productId,
        Long productVariationId,
        String productName,
        String sku,
        String size,
        String color,
        /** What one unit costs now (with any promotion). */
        BigDecimal unitPrice,
        /** The normal price, so the screen can show it struck through. Equal to unitPrice when nothing applies. */
        BigDecimal listPrice,
        String promotionName,
        Integer quantity,
        BigDecimal subtotal,
        String imageUrl
) {

    public static CartItemResponse from(CartItem item, Pricing pricing) {
        ProductVariation variation = item.getProductVariation();
        Pricing.Price price = pricing.priceOf(variation);

        return new CartItemResponse(
                item.getId(),
                variation.getProduct().getId(),
                variation.getId(),
                variation.getProduct().getName(),
                variation.getSku(),
                variation.getSize(),
                variation.getColor(),
                price.sale(),
                price.list(),
                price.promotion() == null ? null : price.promotion().getName(),
                item.getQuantity(),
                price.sale().multiply(BigDecimal.valueOf(item.getQuantity())),
                ImageResponse.urlOf(variation.getProduct().getMainImage()));
    }
}
