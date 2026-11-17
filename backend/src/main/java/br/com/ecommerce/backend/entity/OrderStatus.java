package br.com.ecommerce.backend.entity;

public enum OrderStatus {
    PAID,
    PROCESSING,
    SHIPPED,
    DELIVERED,
    CANCELED;

    public boolean canTransitionTo(OrderStatus next) {
        return switch (this) {
            case PAID -> next == PROCESSING || next == CANCELED;
            case PROCESSING -> next == SHIPPED || next == CANCELED;
            case SHIPPED -> next == DELIVERED;
            case DELIVERED, CANCELED -> false;
        };
    }
}
