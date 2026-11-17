package br.com.ecommerce.backend.dto;

import br.com.ecommerce.backend.entity.ShippingMethod;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;

public record PlaceOrderRequest(
        @NotNull Long addressId,
        @NotNull ShippingMethod shippingMethod,
        @NotNull @Valid PaymentRequest payment
) {
}
