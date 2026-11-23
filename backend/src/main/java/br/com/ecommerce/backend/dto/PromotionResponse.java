package br.com.ecommerce.backend.dto;

import br.com.ecommerce.backend.entity.Product;
import br.com.ecommerce.backend.entity.Promotion;
import br.com.ecommerce.backend.entity.PromotionStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

public record PromotionResponse(
        Long id,
        String name,
        BigDecimal discountPercent,
        LocalDateTime startsAt,
        LocalDateTime endsAt,
        Boolean active,
        PromotionStatus status,
        String category,
        List<ProductRef> products,
        LocalDateTime createdAt
) {

    public record ProductRef(Long id, String name) {
    }

    public static PromotionResponse from(Promotion p) {
        return new PromotionResponse(
                p.getId(), p.getName(), p.getDiscountPercent(), p.getStartsAt(), p.getEndsAt(), p.getActive(),
                p.status(LocalDateTime.now()), p.getCategory(),
                p.getProducts().stream()
                        .sorted(Comparator.comparing(Product::getName))
                        .map(pr -> new ProductRef(pr.getId(), pr.getName()))
                        .toList(),
                p.getCreatedAt());
    }
}
