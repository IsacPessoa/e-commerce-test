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
        @NotBlank @Pattern(
                regexp = "(?i)^(AC|AL|AP|AM|BA|CE|DF|ES|GO|MA|MT|MS|MG|PA|PB|PR|PE|PI|RJ|RN|RS|RO|RR|SC|SP|SE|TO)$",
                message = "must be a valid Brazilian state code (e.g. SP)") String state
) {
}
