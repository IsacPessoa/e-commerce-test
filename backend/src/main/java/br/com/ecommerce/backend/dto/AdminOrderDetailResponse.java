package br.com.ecommerce.backend.dto;

import br.com.ecommerce.backend.entity.Order;

public record AdminOrderDetailResponse(OrderResponse order, String customerName, String customerEmail,
                                       boolean guest) {

    public static AdminOrderDetailResponse from(Order order) {
        return new AdminOrderDetailResponse(
                OrderResponse.from(order), order.contactName(), order.contactEmail(), order.isGuest());
    }
}
