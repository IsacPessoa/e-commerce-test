package br.com.ecommerce.backend.service;

import br.com.ecommerce.backend.entity.Order;
import br.com.ecommerce.backend.entity.OrderStatus;
import br.com.ecommerce.backend.event.OrderPlacedEvent;
import br.com.ecommerce.backend.event.OrderStatusChangedEvent;
import br.com.ecommerce.backend.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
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

    @Async
    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onOrderPlaced(OrderPlacedEvent event) {
        notify(event.orderId(), order -> emailService.send(
                order.getUser().getEmail(),
                "Order PED-" + order.getId() + " confirmed",
                buildConfirmation(order)));
    }

    @Async
    @Transactional(propagation = Propagation.REQUIRES_NEW, readOnly = true)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onStatusChanged(OrderStatusChangedEvent event) {
        notify(event.orderId(), order -> emailService.send(
                order.getUser().getEmail(),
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
        };
    }

    private String buildConfirmation(Order order) {
        String items = order.getItems().stream()
                .map(i -> "  - " + i.getQuantity() + "x " + i.getProductName() + " (" + i.getSku() + ") - R$ "
                        + i.getUnitPrice().multiply(java.math.BigDecimal.valueOf(i.getQuantity())))
                .collect(Collectors.joining("\n"));

        var a = order.getShippingAddress();

        return "Hi " + order.getUser().getName() + ",\n\n"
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
                + "Paid with " + order.getPaymentCardBrand() + " ending in " + order.getPaymentCardLast4() + ".";
    }

    private String buildStatusUpdate(Order order, OrderStatus status) {
        String detail = switch (status) {
            case PROCESSING -> "We started preparing your order.";
            case SHIPPED -> "Your order has been dispatched. Estimated delivery in "
                    + order.getShippingDays() + " day(s).";
            case DELIVERED -> "Your order was delivered. We hope you enjoy it!";
            case CANCELED -> "Your order was canceled and R$ " + order.getTotal() + " was refunded to your "
                    + order.getPaymentCardBrand() + " ending in " + order.getPaymentCardLast4() + ".";
            case PAID -> "Your payment was confirmed.";
        };

        return "Hi " + order.getUser().getName() + ",\n\n" + detail + "\n\nOrder PED-" + order.getId()
                + " - total R$ " + order.getTotal();
    }
}
