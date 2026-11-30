package br.com.ecommerce.backend.service;

import br.com.ecommerce.backend.entity.Order;
import br.com.ecommerce.backend.entity.OrderStatus;
import br.com.ecommerce.backend.entity.PaymentMethod;
import br.com.ecommerce.backend.entity.PaymentStatus;
import br.com.ecommerce.backend.event.OrderAwaitingPaymentEvent;
import br.com.ecommerce.backend.event.OrderPlacedEvent;
import br.com.ecommerce.backend.event.OrderStatusChangedEvent;
import br.com.ecommerce.backend.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.stream.Collectors;

@Slf4j
@Component
@RequiredArgsConstructor
public class OrderNotificationListener {

    private final OrderRepository orderRepository;
    private final EmailService emailService;
    private final OrderAccessTokens accessTokens;

    @Value("${app.frontend-url}")
    private String frontendUrl;

    @Async
    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onOrderPlaced(OrderPlacedEvent event) {
        notify(event.orderId(), order -> emailService.send(
                order.contactEmail(),
                "Order PED-" + order.getId() + " confirmed",
                buildConfirmation(order)));
    }

    @Async
    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onAwaitingPayment(OrderAwaitingPaymentEvent event) {
        notify(event.orderId(), order -> emailService.send(
                order.contactEmail(),
                "Order PED-" + order.getId() + ": " + headline(OrderStatus.AWAITING_PAYMENT),
                buildAwaitingPayment(order)));
    }

    @Async
    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onStatusChanged(OrderStatusChangedEvent event) {
        notify(event.orderId(), order -> emailService.send(
                order.contactEmail(),
                "Order PED-" + order.getId() + ": " + headline(event.status()),
                buildStatusUpdate(order, event.status())));
    }

    private void notify(Long orderId, java.util.function.Consumer<Order> sender) {
        try {
            Order order = orderRepository.findById(orderId).orElseThrow();
            sender.accept(order);
        } catch (Exception ex) {
            log.error("Could not send notification email for order {}", orderId, ex);
        }
    }

    private String headline(OrderStatus status) {
        return switch (status) {
            case PROCESSING -> "we are preparing your order";
            case SHIPPED -> "your order is on its way";
            case DELIVERED -> "your order was delivered";
            case CANCELED -> "your order was canceled";
            case PAID -> "payment confirmed";
            case AWAITING_PAYMENT -> "waiting for your payment";
        };
    }

    private String buildAwaitingPayment(Order order) {
        String deadline = order.getPaymentExpiresAt() == null ? "" : " We are holding your items until "
                + order.getPaymentExpiresAt().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM HH:mm")) + ".";
        String how = order.getPaymentMethod() == PaymentMethod.PIX
                ? "Pay with the Pix code on the order page."
                : "Complete the card payment on the order page.";
        return "Hi " + order.contactName() + ",\n\nWe received order PED-" + order.getId() + " (total R$ "
                + order.getTotal() + ") and it is waiting for your payment." + deadline + "\n" + how
                + (order.isGuest() ? "" : "\n\nOpen the order: " + frontendUrl + "/orders/" + order.getId())
                + trackingLine(order);
    }

    private String buildConfirmation(Order order) {
        String items = order.getItems().stream()
                .map(i -> "  - " + i.getQuantity() + "x " + i.getProductName() + " (" + i.getSku() + ") - R$ "
                        + i.getUnitPrice().multiply(java.math.BigDecimal.valueOf(i.getQuantity())))
                .collect(Collectors.joining("\n"));

        var a = order.getShippingAddress();

        return "Hi " + order.contactName() + ",\n\n"
                + "Thanks for your purchase! Your payment was approved.\n\n"
                + "Order PED-" + order.getId() + "\n"
                + items + "\n\n"
                + "Subtotal: R$ " + order.getSubtotal() + "\n"
                + "Discount: R$ " + order.getDiscount()
                + (order.getCouponCode() != null ? " (coupon " + order.getCouponCode() + ")" : "") + "\n"
                + "Shipping (" + order.getShippingMethod() + "): R$ " + order.getShippingPrice() + "\n"
                + "Total: R$ " + order.getTotal() + "\n\n"
                + "Delivery to: " + a.getRecipient() + ", " + a.getStreet() + ", " + a.getNumber()
                + " - " + a.getNeighborhood() + ", " + a.getCity() + "/" + a.getState() + " (CEP " + a.getCep() + ")\n"
                + "Estimated delivery: " + order.getShippingDays() + " day(s) after dispatch\n\n"
                + paidWith(order)
                + trackingLine(order);
    }

    private String buildStatusUpdate(Order order, OrderStatus status) {
        String detail = switch (status) {
            case PROCESSING -> "We started preparing your order.";
            case SHIPPED -> "Your order has been dispatched. Estimated delivery in "
                    + order.getShippingDays() + " day(s)." + shipmentDetails(order);
            case DELIVERED -> "Your order was delivered. We hope you enjoy it!";
            case CANCELED -> order.getPaymentStatus() == PaymentStatus.CANCELED
                    ? "Your order was canceled. No payment was taken."
                    : "Your order was canceled and R$ " + order.getTotal() + " was refunded to your "
                            + (order.getPaymentMethod() == PaymentMethod.PIX ? "Pix payment."
                            : order.getPaymentCardBrand() + " ending in " + order.getPaymentCardLast4() + ".");
            case PAID -> "Your payment was confirmed.";
            case AWAITING_PAYMENT -> "Your order is waiting for the payment.";
        };

        return "Hi " + order.contactName() + ",\n\n" + detail + "\n\nOrder PED-" + order.getId()
                + " - total R$ " + order.getTotal()
                + trackingLine(order);
    }

    private String paidWith(Order order) {
        if (order.getPaymentMethod() == PaymentMethod.PIX) {
            return "Paid with Pix.";
        }
        return order.getPaymentCardBrand() == null ? "Paid by card."
                : "Paid with " + order.getPaymentCardBrand() + " ending in " + order.getPaymentCardLast4() + ".";
    }

    private String shipmentDetails(Order order) {
        if (order.getTrackingCode() == null) {
            return "";
        }
        return "\n\nCarrier: " + order.getCarrier() + "\nTracking code: " + order.getTrackingCode()
                + (order.getTrackingUrl() != null ? "\nTrack your package: " + order.getTrackingUrl() : "");
    }

    /** Visitors have no account to log into, so every e-mail carries the link to follow (or cancel) the order. */
    private String trackingLine(Order order) {
        if (!order.isGuest()) {
            return "";
        }
        return "\n\nFollow your order: " + frontendUrl + "/pedido/" + accessTokens.issue(order.getId());
    }
}
