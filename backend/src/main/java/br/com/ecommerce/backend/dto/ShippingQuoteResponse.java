package br.com.ecommerce.backend.dto;

import java.math.BigDecimal;
import java.util.List;

public record ShippingQuoteResponse(
        Long addressId,
        String state,
        BigDecimal orderValue,
        BigDecimal freeShippingThreshold,
        List<ShippingOptionResponse> options
) {
}
