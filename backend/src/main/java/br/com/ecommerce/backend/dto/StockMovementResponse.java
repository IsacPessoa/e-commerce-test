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

    private static String actorOf(StockMovement m) {
        if (m.getCreatedBy() != null) {
            return m.getCreatedBy().getEmail();
        }
        // A sale or cancellation by a visitor has no user behind it.
        return m.getOrder() != null && m.getOrder().isGuest() ? "visitante" : "system";
    }

    public static StockMovementResponse from(StockMovement m) {
        return new StockMovementResponse(
                m.getId(),
                m.getProductVariation().getId(),
                m.getDelta(),
                m.getBalanceAfter(),
                m.getReason(),
                m.getNote(),
                m.getOrder() == null ? null : m.getOrder().getId(),
                actorOf(m),
                m.getCreatedAt());
    }
}
