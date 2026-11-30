package br.com.ecommerce.backend.entity;

/** Where the money stands for an order. The order status says where the *shipment* stands. */
public enum PaymentStatus {
    /** Waiting for the customer to pay (a card still to confirm, a Pix still to scan). */
    PENDING,
    PAID,
    /** Never paid: the order was canceled or timed out while waiting. */
    CANCELED,
    /** Paid, then returned to the customer. */
    REFUNDED
}
