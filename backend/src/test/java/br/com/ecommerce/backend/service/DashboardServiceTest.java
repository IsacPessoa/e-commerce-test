package br.com.ecommerce.backend.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class DashboardServiceTest {

    private static BigDecimal d(String v) {
        return new BigDecimal(v);
    }

    @Test
    void percentChangeAgainstThePreviousPeriod() {
        assertThat(DashboardService.changePct(d("150"), d("100"))).isEqualByComparingTo("50.0");
        assertThat(DashboardService.changePct(d("50"), d("100"))).isEqualByComparingTo("-50.0");
        assertThat(DashboardService.changePct(d("100"), d("100"))).isEqualByComparingTo("0.0");
        assertThat(DashboardService.changePct(d("0"), d("100"))).isEqualByComparingTo("-100.0");
    }

    @Test
    void roundsToOneDecimal() {
        assertThat(DashboardService.changePct(d("110"), d("90"))).isEqualByComparingTo("22.2");
        assertThat(DashboardService.changePct(d("2"), d("3"))).isEqualByComparingTo("-33.3");
    }

    @Test
    void hasNoPercentWhenThePreviousPeriodHadNoSales() {
        // "+infinite %" would be noise: the screen shows "new" instead.
        assertThat(DashboardService.changePct(d("100"), d("0"))).isNull();
        assertThat(DashboardService.changePct(d("0"), BigDecimal.ZERO)).isNull();
    }
}
