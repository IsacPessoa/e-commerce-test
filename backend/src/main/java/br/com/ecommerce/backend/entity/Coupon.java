package br.com.ecommerce.backend.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.DynamicUpdate;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.Optional;

// Only changed columns are written. used_count is bumped by atomic UPDATEs when orders are placed or
// canceled; a full-row UPDATE from an admin edit would overwrite it with a stale value.
@DynamicUpdate
@Entity
@Table(name = "coupons")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Coupon {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String code;

    @Enumerated(EnumType.STRING)
    @Column(name = "discount_type")
    private DiscountType discountType;

    @Column(name = "discount_value")
    private BigDecimal discountValue;

    @Column(name = "min_order_value")
    private BigDecimal minOrderValue;

    @Column(name = "starts_at")
    private LocalDateTime startsAt;

    @Column(name = "expires_at")
    private LocalDateTime expiresAt;

    @Column(name = "max_uses")
    private Integer maxUses;

    @Column(name = "used_count")
    private Integer usedCount;

    private Boolean active;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    public CouponStatus status() {
        LocalDateTime now = LocalDateTime.now();
        if (!Boolean.TRUE.equals(active)) {
            return CouponStatus.INACTIVE;
        }
        if (startsAt != null && now.isBefore(startsAt)) {
            return CouponStatus.SCHEDULED;
        }
        if (expiresAt != null && !now.isBefore(expiresAt)) {
            return CouponStatus.EXPIRED;
        }
        if (maxUses != null && usedCount >= maxUses) {
            return CouponStatus.EXHAUSTED;
        }
        return CouponStatus.ACTIVE;
    }

    public Optional<String> validationError(BigDecimal subtotal) {
        LocalDateTime now = LocalDateTime.now();

        if (!Boolean.TRUE.equals(active)) {
            return Optional.of("Coupon is inactive");
        }
        if (startsAt != null && now.isBefore(startsAt)) {
            return Optional.of("Coupon is not valid yet");
        }
        if (expiresAt != null && !now.isBefore(expiresAt)) {
            return Optional.of("Coupon has expired");
        }
        if (maxUses != null && usedCount >= maxUses) {
            return Optional.of("Coupon usage limit reached");
        }
        if (subtotal.compareTo(minOrderValue) < 0) {
            return Optional.of("Minimum order value for this coupon is " + minOrderValue);
        }
        return Optional.empty();
    }

    public BigDecimal calculateDiscount(BigDecimal subtotal) {
        if (discountType == DiscountType.PERCENTAGE) {
            return subtotal.multiply(discountValue)
                    .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        }
        return discountValue.min(subtotal);
    }
}
