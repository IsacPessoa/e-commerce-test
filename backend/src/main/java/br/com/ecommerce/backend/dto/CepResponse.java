package br.com.ecommerce.backend.dto;

public record CepResponse(
        String cep,
        String street,
        String neighborhood,
        String city,
        String state
) {
}
