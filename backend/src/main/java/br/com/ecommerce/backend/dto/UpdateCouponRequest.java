package br.com.ecommerce.backend.dto;

import br.com.ecommerce.backend.entity.DiscountType;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** No code here on purpose: orders keep the code as text (cancel gives the use back by code), so it never changes. */
public record UpdateCouponRequest(
        @NotNull DiscountType discountType,
        @NotNull @Positive @Digits(integer = 8, fraction = 2) BigDecimal discountValue,
        @PositiveOrZero @Digits(integer = 8, fraction = 2) BigDecimal minOrderValue,
        LocalDateTime startsAt,
        LocalDateTime expiresAt,
        @PositiveOrZero Integer maxUses
) {
}
