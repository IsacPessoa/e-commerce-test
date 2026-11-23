package br.com.ecommerce.backend.dto;

import br.com.ecommerce.backend.entity.Product;
import br.com.ecommerce.backend.entity.Promotion;
import br.com.ecommerce.backend.service.Pricing;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record ProductResponse(
        Long id,
        String name,
        String description,
        String category,
        BigDecimal basePrice,
        Boolean active,
        LocalDateTime createdAt,
        List<ProductVariationResponse> variations,
        List<ImageResponse> images,
        /** The promotion running on this product right now, or null. */
        PromotionInfo promotion
) {

    public record PromotionInfo(Long id, String name, BigDecimal discountPercent, LocalDateTime endsAt) {
    }

    public static ProductResponse from(Product product, Pricing pricing) {
        return build(product, false, pricing);
    }

    public static ProductResponse fromPublic(Product product, Pricing pricing) {
        return build(product, true, pricing);
    }

    private static ProductResponse build(Product product, boolean onlyActiveVariations, Pricing pricing) {
        List<ProductVariationResponse> variations = product.getVariations().stream()
                .filter(v -> !onlyActiveVariations || Boolean.TRUE.equals(v.getActive()))
                .map(v -> ProductVariationResponse.from(v, pricing))
                .toList();
        Promotion promotion = pricing.promotionFor(product);

        return new ProductResponse(
                product.getId(), product.getName(), product.getDescription(), product.getCategory(),
                product.getBasePrice(), product.getActive(), product.getCreatedAt(), variations,
                product.getImages().stream().map(ImageResponse::from).toList(),
                promotion == null ? null
                        : new PromotionInfo(promotion.getId(), promotion.getName(), promotion.getDiscountPercent(),
                                promotion.getEndsAt()));
    }
}
