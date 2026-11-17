package br.com.ecommerce.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record AddressRequest(
        String label,
        @NotBlank String recipient,
        @NotBlank @Pattern(regexp = "^\\d{5}-?\\d{3}$", message = "must be a valid CEP (e.g. 01310-100)") String cep,
        @NotBlank String street,
        @NotBlank String number,
        String complement,
        @NotBlank String neighborhood,
        @NotBlank String city,
        @NotBlank @Pattern(regexp = "^[A-Za-z]{2}$", message = "must be a 2-letter state code") String state
) {
}
