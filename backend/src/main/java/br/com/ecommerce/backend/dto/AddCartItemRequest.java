package br.com.ecommerce.backend.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record AddCartItemRequest(
        @NotNull Long productVariationId,
        @NotNull @Positive Integer quantity
) {
}
