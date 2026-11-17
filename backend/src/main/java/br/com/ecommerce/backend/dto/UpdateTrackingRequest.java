package br.com.ecommerce.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Fixes the shipment data of an order that is already on its way (a typo in the code, a wrong carrier). */
public record UpdateTrackingRequest(
        @NotBlank @Size(max = 50) String carrier,
        @NotBlank @Size(max = 60) String trackingCode,
        @Size(max = 500) String trackingUrl
) {
}
