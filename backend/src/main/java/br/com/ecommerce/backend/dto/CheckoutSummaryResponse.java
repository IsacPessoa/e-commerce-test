package br.com.ecommerce.backend.dto;

import br.com.ecommerce.backend.entity.ShippingMethod;

import java.math.BigDecimal;
import java.util.List;

public record CheckoutSummaryResponse(
        List<CartItemResponse> items,
        AddressResponse address,
        String couponCode,
        BigDecimal subtotal,
        BigDecimal discount,
        ShippingMethod shippingMethod,
        BigDecimal shippingPrice,
        int estimatedDays,
        BigDecimal total
) {
}
