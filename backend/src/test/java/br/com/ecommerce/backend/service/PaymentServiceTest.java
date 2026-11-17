package br.com.ecommerce.backend.service;

import br.com.ecommerce.backend.client.FakePaymentGateway;
import br.com.ecommerce.backend.dto.PaymentRequest;
import br.com.ecommerce.backend.dto.PaymentResult;
import br.com.ecommerce.backend.entity.PaymentStatus;
import br.com.ecommerce.backend.exception.InvalidPaymentException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PaymentServiceTest {

    private final PaymentService paymentService = new PaymentService(new FakePaymentGateway());

    private static final BigDecimal AMOUNT = new BigDecimal("119.80");

    private PaymentRequest card(String number, String expiry) {
        return new PaymentRequest("Isac Lima", number, expiry, "123");
    }

    @Test
    void approvesVisaTestCard() {
        PaymentResult result = paymentService.charge(AMOUNT, card("4242 4242 4242 4242", "12/99"));

        assertThat(result.status()).isEqualTo(PaymentStatus.APPROVED);
        assertThat(result.cardBrand()).isEqualTo("VISA");
        assertThat(result.cardLast4()).isEqualTo("4242");
        assertThat(result.transactionId()).startsWith("fake_");
        assertThat(result.declineReason()).isNull();
    }

    @Test
    void detectsMastercard() {
        PaymentResult result = paymentService.charge(AMOUNT, card("5555555555554444", "12/99"));

        assertThat(result.status()).isEqualTo(PaymentStatus.APPROVED);
        assertThat(result.cardBrand()).isEqualTo("MASTERCARD");
    }

    @Test
    void declinesGenericDeclinedCard() {
        PaymentResult result = paymentService.charge(AMOUNT, card("4000000000000002", "12/99"));

        assertThat(result.status()).isEqualTo(PaymentStatus.DECLINED);
        assertThat(result.declineReason()).isEqualTo("Card declined");
    }

    @Test
    void declinesWhenInsufficientFunds() {
        PaymentResult result = paymentService.charge(AMOUNT, card("4000000000009995", "12/99"));

        assertThat(result.status()).isEqualTo(PaymentStatus.DECLINED);
        assertThat(result.declineReason()).isEqualTo("Insufficient funds");
    }

    @Test
    void rejectsCardNumberThatFailsLuhn() {
        assertThatThrownBy(() -> paymentService.charge(AMOUNT, card("4242424242424241", "12/99")))
                .isInstanceOf(InvalidPaymentException.class)
                .hasMessage("Invalid card number");
    }

    @Test
    void rejectsExpiredCard() {
        assertThatThrownBy(() -> paymentService.charge(AMOUNT, card("4242424242424242", "01/20")))
                .isInstanceOf(InvalidPaymentException.class)
                .hasMessage("Card has expired");
    }

    @Test
    void rejectsNonPositiveAmount() {
        assertThatThrownBy(() -> paymentService.charge(BigDecimal.ZERO, card("4242424242424242", "12/99")))
                .isInstanceOf(InvalidPaymentException.class);
    }

    @Test
    void refundReturnsARefundId() {
        String refundId = paymentService.refund("fake_123", AMOUNT);

        assertThat(refundId).startsWith("fake_refund_");
    }

    @Test
    void refundRejectsMissingTransactionOrAmount() {
        assertThatThrownBy(() -> paymentService.refund("", AMOUNT))
                .isInstanceOf(InvalidPaymentException.class);
        assertThatThrownBy(() -> paymentService.refund("fake_123", BigDecimal.ZERO))
                .isInstanceOf(InvalidPaymentException.class);
    }

    @Test
    void resultNeverContainsTheFullCardNumber() {
        PaymentResult result = paymentService.charge(AMOUNT, card("4242424242424242", "12/99"));

        assertThat(result.toString()).doesNotContain("4242424242424242");
    }

    @Test
    void requestToStringMasksSensitiveData() {
        PaymentRequest request = card("4242424242424242", "12/99");

        assertThat(request.toString())
                .doesNotContain("4242424242424242")
                .doesNotContain("123");
    }
}
