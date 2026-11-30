package br.com.ecommerce.backend.client;

import br.com.ecommerce.backend.dto.PaymentRequest;
import br.com.ecommerce.backend.entity.PaymentMethod;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Set;

/**
 * The payment provider, behind an interface so the rest of the shop does not care which one it is.
 * <p>
 * Payments are <b>asynchronous</b>: {@link #create} starts one, and the provider later tells us the result with a
 * notification (a webhook). Only the simulated card finishes on the spot, which keeps local development simple.
 * Which implementation runs is chosen by {@code app.payment.provider} ({@code fake} or {@code stripe}).
 */
public interface PaymentGateway {

    /** Stored with each order, for example {@code STRIPE}. */
    String name();

    Set<PaymentMethod> methods();

    Intent create(NewPayment payment);

    /** Brand and last digits of the card that paid, or null when the provider cannot say. */
    CardDetails cardDetails(String reference);

    /** Releases a payment nobody completed. Best effort: the caller does not depend on it. */
    void cancel(String reference);

    /** Returns the money of a paid payment. Gives back the refund id. */
    String refund(String reference, BigDecimal amount);

    record NewPayment(Long orderId, BigDecimal amount, PaymentMethod method, String description,
                      LocalDateTime expiresAt, PaymentRequest card) {
    }

    enum Outcome {
        /** The customer still has to do something (confirm the card in the browser, scan the Pix). */
        PENDING,
        SUCCEEDED,
        DECLINED
    }

    /**
     * @param reference    the provider's id for this payment; every later notification mentions it
     * @param clientSecret what the browser needs to confirm a card with the provider (null for Pix)
     * @param pixCode      the "copia e cola" text of a Pix charge (null for cards)
     */
    record Intent(String reference, Outcome outcome, String clientSecret, String pixCode, String declineReason,
                  CardDetails card) {
    }

    record CardDetails(String brand, String last4) {
    }
}
