package br.com.ecommerce.backend.dto;

import java.math.BigDecimal;

/** Built straight from a JPQL "select new" in OrderItemRepository, hence a top-level record. */
public record TopProductResponse(Long productId, String name, Long units, BigDecimal revenue) {
}
