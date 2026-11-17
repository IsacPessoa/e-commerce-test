package br.com.ecommerce.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Embeddable
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ShippingAddress {

    @Column(name = "ship_recipient")
    private String recipient;

    @Column(name = "ship_cep")
    private String cep;

    @Column(name = "ship_street")
    private String street;

    @Column(name = "ship_number")
    private String number;

    @Column(name = "ship_complement")
    private String complement;

    @Column(name = "ship_neighborhood")
    private String neighborhood;

    @Column(name = "ship_city")
    private String city;

    @Column(name = "ship_state")
    private String state;
}
