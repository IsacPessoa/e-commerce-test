package br.com.ecommerce.backend.entity;

public enum StockReason {
    INITIAL,
    RESTOCK,
    CORRECTION,
    LOSS,
    SALE,
    CANCELLATION;

    public boolean isManual() {
        return this == RESTOCK || this == CORRECTION || this == LOSS;
    }

    public boolean acceptsDelta(int delta) {
        return switch (this) {
            case INITIAL, RESTOCK, CANCELLATION -> delta > 0;
            case LOSS, SALE -> delta < 0;
            case CORRECTION -> delta != 0;
        };
    }
}
