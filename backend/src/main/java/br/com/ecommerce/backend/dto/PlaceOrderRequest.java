package br.com.ecommerce.backend.dto;

import br.com.ecommerce.backend.entity.ShippingMethod;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;

/**
 * A logged-in customer sends {@code addressId} (a saved address). A visitor sends {@code address} and
 * {@code guest} instead, since nothing is saved for them. The service checks which of the two is required.
 */
public record PlaceOrderRequest(
        Long addressId,
        @Valid AddressRequest address,
        @Valid GuestContact guest,
        @NotNull ShippingMethod shippingMethod,
        /** The total the customer saw. If prices moved since (a promotion ended), the order is refused. */
        @PositiveOrZero BigDecimal expectedTotal,
        @NotNull @Valid PaymentRequest payment
) {
}
