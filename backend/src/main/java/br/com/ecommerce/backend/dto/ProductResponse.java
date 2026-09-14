package br.com.ecommerce.backend.dto;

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
}
