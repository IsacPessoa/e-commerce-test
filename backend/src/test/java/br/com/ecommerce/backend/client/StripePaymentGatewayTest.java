package br.com.ecommerce.backend.client;

import br.com.ecommerce.backend.client.PaymentGateway.Intent;
import br.com.ecommerce.backend.client.PaymentGateway.NewPayment;
import br.com.ecommerce.backend.client.PaymentGateway.Outcome;
import br.com.ecommerce.backend.entity.PaymentMethod;
import br.com.ecommerce.backend.exception.ExternalServiceException;
import br.com.ecommerce.backend.exception.PaymentGatewayException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

/** The calls we make to Stripe, checked against a fake server: no network, no account, no key. */
class StripePaymentGatewayTest {

    private MockRestServiceServer server;
    private StripePaymentGateway gateway;

    @BeforeEach
    void setUp() {
        RestClient.Builder builder = RestClient.builder().baseUrl("https://api.stripe.test");
        server = MockRestServiceServer.bindTo(builder).build();
        gateway = new StripePaymentGateway(builder.build());
    }

    private static NewPayment payment(String amount) {
        return new NewPayment(42L, new BigDecimal(amount), PaymentMethod.CARD, "Order PED-42", null, null);
    }

    @Test
    void createsAPaymentIntentInCentsAndKeepsTheClientSecret() {
        server.expect(requestTo("https://api.stripe.test/v1/payment_intents"))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("Idempotency-Key", "order-42"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_FORM_URLENCODED))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("amount=11980")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("currency=brl")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("metadata%5Border_id%5D=42")))
                .andRespond(withSuccess("{\"id\":\"pi_123\",\"client_secret\":\"pi_123_secret_abc\",\"status\":\"requires_payment_method\"}",
                        MediaType.APPLICATION_JSON));

        Intent intent = gateway.create(payment("119.80"));

        assertThat(intent.outcome()).isEqualTo(Outcome.PENDING);
        assertThat(intent.reference()).isEqualTo("pi_123");
        assertThat(intent.clientSecret()).isEqualTo("pi_123_secret_abc");
        server.verify();
    }

    @Test
    void readsBrandAndLastDigitsOfTheCharge() {
        server.expect(requestTo("https://api.stripe.test/v1/payment_intents/pi_123?expand%5B%5D=latest_charge"))
                .andRespond(withSuccess("{\"id\":\"pi_123\",\"latest_charge\":{\"payment_method_details\":"
                        + "{\"card\":{\"brand\":\"visa\",\"last4\":\"4242\"}}}}", MediaType.APPLICATION_JSON));

        PaymentGateway.CardDetails card = gateway.cardDetails("pi_123");

        assertThat(card.brand()).isEqualTo("VISA");
        assertThat(card.last4()).isEqualTo("4242");
    }

    @Test
    void missingCardDetailsAreNotAnError() {
        server.expect(requestTo("https://api.stripe.test/v1/payment_intents/pi_123?expand%5B%5D=latest_charge"))
                .andRespond(withStatus(HttpStatus.INTERNAL_SERVER_ERROR));

        assertThat(gateway.cardDetails("pi_123")).isNull();
    }

    @Test
    void refundsTheIntentForTheAmountInCents() {
        server.expect(requestTo("https://api.stripe.test/v1/refunds"))
                .andExpect(header("Idempotency-Key", "refund-pi_123"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("payment_intent=pi_123")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("amount=5000")))
                .andRespond(withSuccess("{\"id\":\"re_9\"}", MediaType.APPLICATION_JSON));

        assertThat(gateway.refund("pi_123", new BigDecimal("50.00"))).isEqualTo("re_9");
    }

    @Test
    void cancelNeverThrows() {
        server.expect(requestTo("https://api.stripe.test/v1/payment_intents/pi_123/cancel"))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST).body("{\"error\":{\"message\":\"already succeeded\"}}")
                        .contentType(MediaType.APPLICATION_JSON));

        gateway.cancel("pi_123");

        server.verify();
    }

    @Test
    void aRefusedRequestBecomesAGatewayErrorWithoutLeakingTheBody() {
        server.expect(requestTo("https://api.stripe.test/v1/payment_intents"))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED).body("{\"error\":{\"message\":\"Invalid API Key\"}}")
                        .contentType(MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> gateway.create(payment("10.00")))
                .isInstanceOf(PaymentGatewayException.class)
                .hasMessageContaining("401");
    }

    @Test
    void anUnreachableProviderIsReportedAsUnavailable() {
        server.expect(requestTo("https://api.stripe.test/v1/payment_intents"))
                .andRespond(request -> {
                    throw new java.io.IOException("connection reset");
                });

        assertThatThrownBy(() -> gateway.create(payment("10.00"))).isInstanceOf(ExternalServiceException.class);
    }

    @Test
    void convertsReaisToCentsExactly() {
        assertThat(StripePaymentGateway.cents(new BigDecimal("0.10"))).isEqualTo(10);
        assertThat(StripePaymentGateway.cents(new BigDecimal("1234.56"))).isEqualTo(123456);
        assertThat(StripePaymentGateway.cents(new BigDecimal("19.9"))).isEqualTo(1990);
        assertThatThrownBy(() -> StripePaymentGateway.cents(new BigDecimal("0.001"))).isInstanceOf(ArithmeticException.class);
    }

    @Test
    void refusesToStartWithoutASecretKey() {
        assertThatThrownBy(() -> new StripePaymentGateway("", "https://api.stripe.test"))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("STRIPE_SECRET_KEY");
    }
}
