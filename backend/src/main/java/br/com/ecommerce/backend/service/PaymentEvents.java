package br.com.ecommerce.backend.service;

import br.com.ecommerce.backend.client.PaymentGateway;
import br.com.ecommerce.backend.entity.Order;
import br.com.ecommerce.backend.entity.OrderStatus;
import br.com.ecommerce.backend.entity.PaymentStatus;
import br.com.ecommerce.backend.repository.OrderRepository;
import br.com.ecommerce.backend.repository.PaymentEventRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * Applies what the payment provider tells us. This is where a webhook becomes a change to an order, and it has
 * to survive how webhooks really behave: the same event can arrive twice, events can arrive late or out of
 * order, and a payment can complete after we have already given up on the order.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentEvents {

    public enum Type {
        SUCCEEDED, FAILED, CANCELED
    }

    /**
     * @param eventId   the provider's id of this notification; what makes a repeat harmless
     * @param reference the provider's id of the payment, which the order stores
     * @param card      only for SUCCEEDED, and only when the provider told us
     * @param reason    only for FAILED
     */
    public record Notice(String eventId, String provider, String eventType, Type type, String reference,
                         PaymentGateway.CardDetails card, String reason) {
    }

    public enum Result {
        APPLIED, DUPLICATE, UNKNOWN_PAYMENT, IGNORED
    }

    private final PaymentEventRepository events;
    private final OrderRepository orderRepository;
    private final OrderService orderService;
    private final PaymentService paymentService;

    /**
     * One transaction for everything, including the record that this event was seen. If anything fails the record
     * rolls back too, so the provider's retry is handled from scratch instead of being swallowed as a duplicate.
     */
    @Transactional
    public Result handle(Notice notice) {
        if (events.insertIfNew(notice.eventId(), notice.provider(), notice.eventType()) == 0) {
            log.info("Payment event {} already handled", notice.eventId());
            return Result.DUPLICATE;
        }

        Optional<Long> orderId = orderRepository.findIdByPaymentReference(notice.reference());
        if (orderId.isEmpty()) {
            // Not an error worth a retry: it may belong to another system sharing the provider account.
            log.warn("Payment event {} is about an unknown payment {}", notice.eventId(), notice.reference());
            return Result.UNKNOWN_PAYMENT;
        }
        // Same lock as every other change to an order, so this cannot interleave with a cancel or the expiry job.
        Order order = orderRepository.findByIdForUpdate(orderId.get()).orElseThrow();

        return switch (notice.type()) {
            case SUCCEEDED -> succeeded(order, notice);
            case FAILED -> failed(order, notice);
            case CANCELED -> canceled(order);
        };
    }

    private Result succeeded(Order order, Notice notice) {
        if (order.isAwaitingPayment()) {
            orderService.settlePaid(order, notice.card());
            return Result.APPLIED;
        }
        if (order.getStatus() == OrderStatus.CANCELED && order.getPaymentStatus() == PaymentStatus.CANCELED) {
            // The money arrived after we had released the stock. Keep nothing we cannot deliver: give it back.
            String refundId = paymentService.refund(order.getPaymentTransactionId(), order.getTotal());
            order.setPaymentStatus(PaymentStatus.REFUNDED);
            order.setUpdatedAt(LocalDateTime.now());
            order.addHistory(OrderStatus.CANCELED, "Payment arrived after the order was canceled. Refunded (" + refundId + ")");
            log.warn("Late payment for canceled order {} refunded as {}", order.getId(), refundId);
            return Result.APPLIED;
        }
        return Result.IGNORED;
    }

    private Result failed(Order order, Notice notice) {
        if (!order.isAwaitingPayment()) {
            return Result.IGNORED;
        }
        orderService.recordPaymentFailure(order, notice.reason() == null ? "Payment failed" : notice.reason());
        return Result.APPLIED;
    }

    private Result canceled(Order order) {
        if (!order.isAwaitingPayment()) {
            return Result.IGNORED;
        }
        orderService.cancelUnpaid(order, "Payment canceled by the payment provider");
        return Result.APPLIED;
    }
}
