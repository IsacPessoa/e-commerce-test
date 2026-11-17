package br.com.ecommerce.backend.dto;

import br.com.ecommerce.backend.entity.Order;
import br.com.ecommerce.backend.entity.OrderItem;
import br.com.ecommerce.backend.entity.OrderStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record OrderSummaryResponse(
        Long id,
        String number,
        OrderStatus status,
        LocalDateTime createdAt,
        BigDecimal total,
        int itemCount
) {

    public static OrderSummaryResponse from(Order order) {
        int itemCount = order.getItems().stream().mapToInt(OrderItem::getQuantity).sum();

        return new OrderSummaryResponse(
                order.getId(), "PED-" + order.getId(), order.getStatus(),
                order.getCreatedAt(), order.getTotal(), itemCount);
    }
}
