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
        List<ProductVariationResponse> variations
) {

    public static ProductResponse from(Product product) {
        List<ProductVariationResponse> variations = product.getVariations().stream()
                .map(v -> new ProductVariationResponse(
                        v.getId(), v.getSku(), v.getSize(), v.getColor(),
                        v.getPrice(), v.getStockQuantity(), v.getActive()))
                .toList();

        return new ProductResponse(
                product.getId(), product.getName(), product.getDescription(), product.getCategory(),
                product.getBasePrice(), product.getActive(), product.getCreatedAt(), variations);
    }
}
