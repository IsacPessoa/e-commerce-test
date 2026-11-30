package br.com.ecommerce.backend.service;

import br.com.ecommerce.backend.client.PaymentGateway;
import br.com.ecommerce.backend.dto.PaymentRequest;
import br.com.ecommerce.backend.entity.Order;
import br.com.ecommerce.backend.entity.PaymentMethod;
import br.com.ecommerce.backend.exception.InvalidPaymentException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Set;

/** The shop's view of the payment provider: what is offered, how long an unpaid order is held, and the calls we make. */
@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentService {

    private final PaymentGateway gateway;

    @Value("${app.payment.expiry-minutes:30}")
    private int expiryMinutes;

    @Value("${app.payment.stripe.publishable-key:}")
    private String publishableKey;

    public String provider() {
        return gateway.name();
    }

    public Set<PaymentMethod> methods() {
        return gateway.methods();
    }

    public int expiryMinutes() {
        return expiryMinutes;
    }

    /** Public by design: the browser needs it to start Stripe.js. It is never the secret key. */
    public String publishableKey() {
        return "STRIPE".equals(gateway.name()) ? publishableKey : null;
    }

    public LocalDateTime expiryFrom(LocalDateTime now) {
        return now.plusMinutes(expiryMinutes);
    }

    public PaymentGateway.Intent start(Order order, PaymentRequest request) {
        PaymentMethod method = request.methodOrDefault();
        if (!gateway.methods().contains(method)) {
            throw new InvalidPaymentException("Payment method " + method + " is not available");
        }
        if (order.getTotal() == null || order.getTotal().signum() <= 0) {
            throw new InvalidPaymentException("Payment amount must be greater than zero");
        }
        return gateway.create(new PaymentGateway.NewPayment(
                order.getId(), order.getTotal(), method, "Ateliê order PED-" + order.getId(),
                order.getPaymentExpiresAt(), request));
    }

    public PaymentGateway.CardDetails cardDetails(String reference) {
        return gateway.cardDetails(reference);
    }

    /** Drops a payment nobody completed. A failure here must never stop the order from being canceled. */
    public void cancel(String reference) {
        if (reference == null || reference.isBlank()) {
            return;
        }
        try {
            gateway.cancel(reference);
        } catch (RuntimeException ex) {
            log.warn("Could not cancel payment {}: {}", reference, ex.getMessage());
        }
    }

    public String refund(String reference, BigDecimal amount) {
        if (reference == null || reference.isBlank() || amount == null || amount.signum() <= 0) {
            throw new InvalidPaymentException("A refund needs a payment and a positive amount");
        }
        return gateway.refund(reference, amount);
    }
}
