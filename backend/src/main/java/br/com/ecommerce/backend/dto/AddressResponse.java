package br.com.ecommerce.backend.dto;

public record AddressResponse(
        Long id,
        String label,
        String recipient,
        String cep,
        String street,
        String number,
        String complement,
        String neighborhood,
        String city,
        String state
) {
}
