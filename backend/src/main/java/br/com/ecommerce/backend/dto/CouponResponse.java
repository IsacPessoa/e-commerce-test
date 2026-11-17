package br.com.ecommerce.backend.dto;

import br.com.ecommerce.backend.entity.Coupon;
import br.com.ecommerce.backend.entity.CouponStatus;
import br.com.ecommerce.backend.entity.DiscountType;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record CouponResponse(
        Long id,
        String code,
        DiscountType discountType,
        BigDecimal discountValue,
        BigDecimal minOrderValue,
        LocalDateTime startsAt,
        LocalDateTime expiresAt,
        Integer maxUses,
        Integer usedCount,
        Boolean active,
        CouponStatus status,
        LocalDateTime createdAt
) {

    public static CouponResponse from(Coupon c) {
        return new CouponResponse(c.getId(), c.getCode(), c.getDiscountType(), c.getDiscountValue(),
                c.getMinOrderValue(), c.getStartsAt(), c.getExpiresAt(), c.getMaxUses(), c.getUsedCount(),
                c.getActive(), c.status(), c.getCreatedAt());
    }
}
