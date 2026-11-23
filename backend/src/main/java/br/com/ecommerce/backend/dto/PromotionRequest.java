package br.com.ecommerce.backend.dto;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/** Create and edit use the same fields. At least one product or a category must be chosen (checked in the service). */
public record PromotionRequest(
        @NotBlank @Size(max = 100) String name,
        @NotNull @DecimalMin("1.00") @DecimalMax("90.00") @Digits(integer = 2, fraction = 2) BigDecimal discountPercent,
        LocalDateTime startsAt,
        LocalDateTime endsAt,
        @Size(max = 100) String category,
        List<Long> productIds
) {
}
