package br.com.ecommerce.backend.entity;

public enum OrderStatus {
    /** Created, stock and coupon reserved, nothing paid yet. Only the payment provider (or a timeout) moves it on. */
    AWAITING_PAYMENT,
    PAID,
    PROCESSING,
    SHIPPED,
    DELIVERED,
    CANCELED;

    public boolean canTransitionTo(OrderStatus next) {
        return switch (this) {
            case AWAITING_PAYMENT -> next == PAID || next == CANCELED;
            case PAID -> next == PROCESSING || next == CANCELED;
            case PROCESSING -> next == SHIPPED || next == CANCELED;
            case SHIPPED -> next == DELIVERED;
            case DELIVERED, CANCELED -> false;
        };
    }
}
