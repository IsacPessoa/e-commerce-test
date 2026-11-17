package br.com.ecommerce.backend.dto;

import br.com.ecommerce.backend.entity.Order;
import br.com.ecommerce.backend.entity.OrderItem;
import br.com.ecommerce.backend.entity.OrderStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record AdminOrderSummaryResponse(
        Long id,
        String number,
        OrderStatus status,
        LocalDateTime createdAt,
        BigDecimal total,
        int itemCount,
        String customerName,
        String customerEmail,
        boolean guest
) {

    public static AdminOrderSummaryResponse from(Order order) {
        return new AdminOrderSummaryResponse(
                order.getId(), "PED-" + order.getId(), order.getStatus(), order.getCreatedAt(), order.getTotal(),
                order.getItems().stream().mapToInt(OrderItem::getQuantity).sum(),
                order.contactName(), order.contactEmail(), order.isGuest());
    }
}
