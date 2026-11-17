package br.com.ecommerce.backend.dto;

import br.com.ecommerce.backend.entity.StockMovement;
import br.com.ecommerce.backend.entity.StockReason;

import java.time.LocalDateTime;

public record StockMovementResponse(
        Long id,
        Long variationId,
        int delta,
        int balanceAfter,
        StockReason reason,
        String note,
        Long orderId,
        String actor,
        LocalDateTime createdAt
) {

    public static StockMovementResponse from(StockMovement m) {
        return new StockMovementResponse(
                m.getId(),
                m.getProductVariation().getId(),
                m.getDelta(),
                m.getBalanceAfter(),
                m.getReason(),
                m.getNote(),
                m.getOrder() == null ? null : m.getOrder().getId(),
                m.getCreatedBy() == null ? "system" : m.getCreatedBy().getEmail(),
                m.getCreatedAt());
    }
}
