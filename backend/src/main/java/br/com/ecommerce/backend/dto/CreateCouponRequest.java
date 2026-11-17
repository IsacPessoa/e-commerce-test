package br.com.ecommerce.backend.dto;

import br.com.ecommerce.backend.entity.DiscountType;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record CreateCouponRequest(
        @NotNull @Pattern(regexp = "^\\s*[A-Za-z0-9_-]{3,50}\\s*$",
                message = "must have 3 to 50 characters: letters, digits, '-' or '_' (surrounding spaces are ignored)") String code,
        @NotNull DiscountType discountType,
        @NotNull @Positive @Digits(integer = 8, fraction = 2) BigDecimal discountValue,
        @PositiveOrZero @Digits(integer = 8, fraction = 2) BigDecimal minOrderValue,
        LocalDateTime startsAt,
        LocalDateTime expiresAt,
        @PositiveOrZero Integer maxUses
) {
}
