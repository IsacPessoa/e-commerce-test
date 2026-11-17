package br.com.ecommerce.backend.dto;

import br.com.ecommerce.backend.entity.ShippingMethod;

import java.math.BigDecimal;

public record ShippingOptionResponse(
        ShippingMethod method,
        BigDecimal price,
        int estimatedDays,
        boolean free
) {
}
