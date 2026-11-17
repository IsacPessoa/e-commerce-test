package br.com.ecommerce.backend.dto;

import java.util.List;

public record ShippingEstimateResponse(
        String place,
        String state,
        List<ShippingOptionResponse> options
) {
}
