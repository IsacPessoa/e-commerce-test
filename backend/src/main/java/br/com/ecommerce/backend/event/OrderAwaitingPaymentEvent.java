package br.com.ecommerce.backend.event;

/** An order was created and is waiting for the customer to pay. */
public record OrderAwaitingPaymentEvent(Long orderId) {
}
