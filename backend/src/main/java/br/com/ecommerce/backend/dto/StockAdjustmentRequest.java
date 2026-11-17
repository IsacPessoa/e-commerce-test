package br.com.ecommerce.backend.dto;

import br.com.ecommerce.backend.entity.StockReason;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record StockAdjustmentRequest(
        @NotNull StockReason reason,
        @NotNull Integer delta,
        @Size(max = 255) String note
) {
}
