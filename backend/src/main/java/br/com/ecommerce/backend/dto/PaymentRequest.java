package br.com.ecommerce.backend.dto;

import br.com.ecommerce.backend.entity.PaymentMethod;
import jakarta.validation.constraints.Pattern;

/**
 * How the customer wants to pay. With a real provider the card never reaches this server (the browser sends it
 * straight to the provider), so {@code method} alone is enough. The card fields exist for the simulated provider.
 */
public record PaymentRequest(
        /** Defaults to CARD. */
        PaymentMethod method,
        String cardHolder,
        @Pattern(regexp = "^[0-9 ]{13,23}$", message = "must contain only digits and spaces") String cardNumber,
        @Pattern(regexp = "^(0[1-9]|1[0-2])/\\d{2}$", message = "must be in MM/YY format") String expiry,
        @Pattern(regexp = "^\\d{3,4}$", message = "must have 3 or 4 digits") String cvv
) {

    public PaymentMethod methodOrDefault() {
        return method == null ? PaymentMethod.CARD : method;
    }

    @Override
    public String toString() {
        return "PaymentRequest[method=" + method + ", cardHolder=" + cardHolder + ", cardNumber=****, expiry=****, cvv=***]";
    }
}
