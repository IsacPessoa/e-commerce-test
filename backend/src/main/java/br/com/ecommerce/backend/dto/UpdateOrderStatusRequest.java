package br.com.ecommerce.backend.dto;

import br.com.ecommerce.backend.entity.OrderStatus;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateOrderStatusRequest(
        @NotNull OrderStatus status,
        @Size(max = 255) String note,
        @Size(max = 50) String carrier,
        @Size(max = 60) String trackingCode,
        @Size(max = 500) String trackingUrl
) {
}
