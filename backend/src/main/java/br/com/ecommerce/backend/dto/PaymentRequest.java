package br.com.ecommerce.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record PaymentRequest(
        @NotBlank String cardHolder,
        @NotBlank @Pattern(regexp = "^[0-9 ]{13,23}$", message = "must contain only digits and spaces") String cardNumber,
        @NotBlank @Pattern(regexp = "^(0[1-9]|1[0-2])/\\d{2}$", message = "must be in MM/YY format") String expiry,
        @NotBlank @Pattern(regexp = "^\\d{3,4}$", message = "must have 3 or 4 digits") String cvv
) {

    @Override
    public String toString() {
        return "PaymentRequest[cardHolder=" + cardHolder + ", cardNumber=****, expiry=****, cvv=***]";
    }
}
