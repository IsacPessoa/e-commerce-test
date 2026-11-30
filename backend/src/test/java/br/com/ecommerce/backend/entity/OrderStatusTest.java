package br.com.ecommerce.backend.entity;

import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class OrderStatusTest {

    @Test
    void anUnpaidOrderCanOnlyBePaidOrCanceled() {
        assertThat(allowedFrom(OrderStatus.AWAITING_PAYMENT))
                .containsExactlyInAnyOrder(OrderStatus.PAID, OrderStatus.CANCELED);
    }

    @Test
    void nothingGoesBackToAwaitingPayment() {
        for (OrderStatus from : OrderStatus.values()) {
            assertThat(from.canTransitionTo(OrderStatus.AWAITING_PAYMENT)).as("from %s", from).isFalse();
        }
    }

    @Test
    void allowsOnlyTheExpectedTransitions() {
        assertThat(allowedFrom(OrderStatus.PAID))
                .containsExactlyInAnyOrder(OrderStatus.PROCESSING, OrderStatus.CANCELED);
        assertThat(allowedFrom(OrderStatus.PROCESSING))
                .containsExactlyInAnyOrder(OrderStatus.SHIPPED, OrderStatus.CANCELED);
        assertThat(allowedFrom(OrderStatus.SHIPPED))
                .containsExactly(OrderStatus.DELIVERED);
    }

    @Test
    void finalStatusesAllowNothing() {
        assertThat(allowedFrom(OrderStatus.DELIVERED)).isEmpty();
        assertThat(allowedFrom(OrderStatus.CANCELED)).isEmpty();
    }

    @Test
    void neverAllowsStayingInTheSameStatus() {
        for (OrderStatus status : OrderStatus.values()) {
            assertThat(status.canTransitionTo(status)).isFalse();
        }
    }

    @Test
    void cannotCancelOnceShipped() {
        assertThat(OrderStatus.SHIPPED.canTransitionTo(OrderStatus.CANCELED)).isFalse();
        assertThat(OrderStatus.DELIVERED.canTransitionTo(OrderStatus.CANCELED)).isFalse();
    }

    private Set<OrderStatus> allowedFrom(OrderStatus from) {
        Set<OrderStatus> allowed = EnumSet.noneOf(OrderStatus.class);
        for (OrderStatus to : OrderStatus.values()) {
            if (from.canTransitionTo(to)) {
                allowed.add(to);
            }
        }
        return allowed;
    }
}
