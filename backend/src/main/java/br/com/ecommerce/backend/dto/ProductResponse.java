package br.com.ecommerce.backend.dto;

import br.com.ecommerce.backend.entity.Product;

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
        List<ImageResponse> images
) {

    public static ProductResponse from(Product product) {
        return build(product, false);
    }

    public static ProductResponse fromPublic(Product product) {
        return build(product, true);
    }

    private static ProductResponse build(Product product, boolean onlyActiveVariations) {
        List<ProductVariationResponse> variations = product.getVariations().stream()
                .filter(v -> !onlyActiveVariations || Boolean.TRUE.equals(v.getActive()))
                .map(ProductVariationResponse::from)
                .toList();

        return new ProductResponse(
                product.getId(), product.getName(), product.getDescription(), product.getCategory(),
                product.getBasePrice(), product.getActive(), product.getCreatedAt(), variations,
                product.getImages().stream().map(ImageResponse::from).toList());
    }
}
