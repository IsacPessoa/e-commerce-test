package br.com.ecommerce.backend.dto;

import br.com.ecommerce.backend.entity.Address;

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

    public static AddressResponse from(Address a) {
        return new AddressResponse(a.getId(), a.getLabel(), a.getRecipient(), a.getCep(), a.getStreet(),
                a.getNumber(), a.getComplement(), a.getNeighborhood(), a.getCity(), a.getState());
    }
}
