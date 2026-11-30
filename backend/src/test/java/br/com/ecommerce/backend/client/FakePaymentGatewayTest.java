package br.com.ecommerce.backend.client;

import br.com.ecommerce.backend.client.PaymentGateway.Intent;
import br.com.ecommerce.backend.client.PaymentGateway.NewPayment;
import br.com.ecommerce.backend.client.PaymentGateway.Outcome;
import br.com.ecommerce.backend.dto.PaymentRequest;
import br.com.ecommerce.backend.entity.PaymentMethod;
import br.com.ecommerce.backend.exception.InvalidPaymentException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FakePaymentGatewayTest {

    private static final BigDecimal AMOUNT = new BigDecimal("119.80");

    private final FakePaymentGateway gateway = new FakePaymentGateway();

    private static PaymentRequest card(String number, String expiry) {
        return new PaymentRequest(PaymentMethod.CARD, "Isac Lima", number, expiry, "123");
    }

    private Intent pay(PaymentRequest card) {
        return gateway.create(new NewPayment(1L, AMOUNT, PaymentMethod.CARD, "test", null, card));
    }

    @Test
    void approvesVisaTestCardAtOnce() {
        Intent intent = pay(card("4242 4242 4242 4242", "12/99"));

        assertThat(intent.outcome()).isEqualTo(Outcome.SUCCEEDED);
        assertThat(intent.card().brand()).isEqualTo("VISA");
        assertThat(intent.card().last4()).isEqualTo("4242");
        assertThat(intent.reference()).startsWith("fake_");
        assertThat(intent.declineReason()).isNull();
    }

    @Test
    void detectsMastercard() {
        Intent intent = pay(card("5555555555554444", "12/99"));

        assertThat(intent.outcome()).isEqualTo(Outcome.SUCCEEDED);
        assertThat(intent.card().brand()).isEqualTo("MASTERCARD");
    }

    @Test
    void declinesGenericDeclinedCard() {
        Intent intent = pay(card("4000000000000002", "12/99"));

        assertThat(intent.outcome()).isEqualTo(Outcome.DECLINED);
        assertThat(intent.declineReason()).isEqualTo("Card declined");
        assertThat(intent.card()).isNull();
    }

    @Test
    void declinesWhenInsufficientFunds() {
        Intent intent = pay(card("4000000000009995", "12/99"));

        assertThat(intent.outcome()).isEqualTo(Outcome.DECLINED);
        assertThat(intent.declineReason()).isEqualTo("Insufficient funds");
    }

    @Test
    void rejectsCardNumberThatFailsLuhn() {
        assertThatThrownBy(() -> pay(card("4242424242424241", "12/99")))
                .isInstanceOf(InvalidPaymentException.class)
                .hasMessage("Invalid card number");
    }

    @Test
    void rejectsExpiredCard() {
        assertThatThrownBy(() -> pay(card("4242424242424242", "01/20")))
                .isInstanceOf(InvalidPaymentException.class)
                .hasMessage("Card has expired");
    }

    @Test
    void rejectsACardPaymentWithoutCardDetails() {
        assertThatThrownBy(() -> pay(new PaymentRequest(PaymentMethod.CARD, null, null, null, null)))
                .isInstanceOf(InvalidPaymentException.class);
    }

    @Test
    void rejectsNonPositiveAmount() {
        assertThatThrownBy(() -> gateway.create(new NewPayment(
                1L, BigDecimal.ZERO, PaymentMethod.CARD, "test", null, card("4242424242424242", "12/99"))))
                .isInstanceOf(InvalidPaymentException.class);
    }

    @Test
    void pixStaysPendingAndCarriesACopyAndPasteCode() {
        Intent intent = gateway.create(new NewPayment(7L, AMOUNT, PaymentMethod.PIX, "test", null, null));

        assertThat(intent.outcome()).isEqualTo(Outcome.PENDING);
        assertThat(intent.reference()).startsWith("fake_pix_");
        assertThat(intent.pixCode()).startsWith("000201").contains("11980");
        assertThat(intent.clientSecret()).isNull();
    }

    @Test
    void refundReturnsARefundId() {
        assertThat(gateway.refund("fake_123", AMOUNT)).startsWith("fake_refund_");
    }

    @Test
    void refundRejectsMissingReferenceOrAmount() {
        assertThatThrownBy(() -> gateway.refund("", AMOUNT)).isInstanceOf(InvalidPaymentException.class);
        assertThatThrownBy(() -> gateway.refund("fake_123", BigDecimal.ZERO)).isInstanceOf(InvalidPaymentException.class);
    }

    @Test
    void requestToStringMasksSensitiveData() {
        PaymentRequest request = card("4242424242424242", "12/99");

        assertThat(request.toString()).doesNotContain("4242424242424242").doesNotContain("123");
    }
}
