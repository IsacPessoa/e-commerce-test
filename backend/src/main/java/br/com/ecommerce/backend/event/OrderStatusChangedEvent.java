package br.com.ecommerce.backend.event;

import br.com.ecommerce.backend.entity.OrderStatus;

public record OrderStatusChangedEvent(Long orderId, OrderStatus status) {
}
