package br.com.ecommerce.backend.entity;

import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class CouponStatusTest {

    private Coupon coupon() {
        Coupon c = new Coupon();
        c.setActive(true);
        c.setUsedCount(0);
        return c;
    }

    @Test
    void activeByDefault() {
        assertThat(coupon().status()).isEqualTo(CouponStatus.ACTIVE);
    }

    @Test
    void reportsEachState() {
        Coupon inactive = coupon();
        inactive.setActive(false);
        assertThat(inactive.status()).isEqualTo(CouponStatus.INACTIVE);

        Coupon scheduled = coupon();
        scheduled.setStartsAt(LocalDateTime.now().plusDays(1));
        assertThat(scheduled.status()).isEqualTo(CouponStatus.SCHEDULED);

        Coupon expired = coupon();
        expired.setExpiresAt(LocalDateTime.now().minusMinutes(1));
        assertThat(expired.status()).isEqualTo(CouponStatus.EXPIRED);

        Coupon exhausted = coupon();
        exhausted.setMaxUses(3);
        exhausted.setUsedCount(3);
        assertThat(exhausted.status()).isEqualTo(CouponStatus.EXHAUSTED);

        Coupon stillHasUses = coupon();
        stillHasUses.setMaxUses(3);
        stillHasUses.setUsedCount(2);
        assertThat(stillHasUses.status()).isEqualTo(CouponStatus.ACTIVE);
    }

    @Test
    void inactiveWinsOverTheOtherStates() {
        Coupon c = coupon();
        c.setActive(false);
        c.setExpiresAt(LocalDateTime.now().minusDays(1));
        c.setMaxUses(0);
        assertThat(c.status()).isEqualTo(CouponStatus.INACTIVE);
    }

    @Test
    void statusAgreesWithValidationError() {
        Coupon c = coupon();
        c.setMinOrderValue(java.math.BigDecimal.ZERO);
        c.setExpiresAt(LocalDateTime.now().minusDays(1));
        assertThat(c.validationError(java.math.BigDecimal.TEN)).isPresent();
        assertThat(c.status()).isEqualTo(CouponStatus.EXPIRED);
    }
}
