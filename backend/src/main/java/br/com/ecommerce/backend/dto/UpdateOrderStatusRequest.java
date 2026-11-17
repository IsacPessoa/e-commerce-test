package br.com.ecommerce.backend.dto;

import br.com.ecommerce.backend.entity.OrderStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateOrderStatusRequest(
        @NotNull OrderStatus status,
        @Size(max = 255) String note
) {
}
