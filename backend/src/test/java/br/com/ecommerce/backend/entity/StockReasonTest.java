package br.com.ecommerce.backend.entity;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class StockReasonTest {

    @Test
    void onlyRestockLossAndCorrectionAreManual() {
        assertThat(StockReason.RESTOCK.isManual()).isTrue();
        assertThat(StockReason.LOSS.isManual()).isTrue();
        assertThat(StockReason.CORRECTION.isManual()).isTrue();

        assertThat(StockReason.INITIAL.isManual()).isFalse();
        assertThat(StockReason.SALE.isManual()).isFalse();
        assertThat(StockReason.CANCELLATION.isManual()).isFalse();
    }

    @Test
    void entriesMustBePositiveAndExitsNegative() {
        assertThat(StockReason.RESTOCK.acceptsDelta(5)).isTrue();
        assertThat(StockReason.RESTOCK.acceptsDelta(-5)).isFalse();

        assertThat(StockReason.LOSS.acceptsDelta(-2)).isTrue();
        assertThat(StockReason.LOSS.acceptsDelta(2)).isFalse();

        assertThat(StockReason.SALE.acceptsDelta(-1)).isTrue();
        assertThat(StockReason.CANCELLATION.acceptsDelta(1)).isTrue();
        assertThat(StockReason.INITIAL.acceptsDelta(10)).isTrue();
    }

    @Test
    void correctionAcceptsEitherSignButNeverZero() {
        assertThat(StockReason.CORRECTION.acceptsDelta(3)).isTrue();
        assertThat(StockReason.CORRECTION.acceptsDelta(-3)).isTrue();
        assertThat(StockReason.CORRECTION.acceptsDelta(0)).isFalse();
    }

    @Test
    void noReasonAcceptsZero() {
        for (StockReason reason : StockReason.values()) {
            assertThat(reason.acceptsDelta(0)).isFalse();
        }
    }
}
