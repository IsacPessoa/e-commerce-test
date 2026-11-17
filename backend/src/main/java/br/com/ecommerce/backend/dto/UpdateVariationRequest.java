package br.com.ecommerce.backend.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record UpdateVariationRequest(
        @NotBlank String sku,
        String size,
        String color,
        @NotNull @Positive BigDecimal price
) {
}
