package br.com.ecommerce.backend.service;

import br.com.ecommerce.backend.dto.PaymentResult;
import br.com.ecommerce.backend.dto.PlaceOrderRequest;
import br.com.ecommerce.backend.entity.Address;
import br.com.ecommerce.backend.entity.Cart;
import br.com.ecommerce.backend.entity.CartItem;
import br.com.ecommerce.backend.entity.Order;
import br.com.ecommerce.backend.entity.OrderItem;
import br.com.ecommerce.backend.entity.OrderStatus;
import br.com.ecommerce.backend.entity.PaymentStatus;
import br.com.ecommerce.backend.entity.ProductVariation;
import br.com.ecommerce.backend.entity.ShippingAddress;
import br.com.ecommerce.backend.entity.User;
import br.com.ecommerce.backend.event.OrderPlacedEvent;
import br.com.ecommerce.backend.event.OrderStatusChangedEvent;
import br.com.ecommerce.backend.exception.InsufficientStockException;
import br.com.ecommerce.backend.exception.InvalidCouponException;
import br.com.ecommerce.backend.exception.InvalidStatusTransitionException;
import br.com.ecommerce.backend.exception.PaymentDeclinedException;
import br.com.ecommerce.backend.exception.ResourceNotFoundException;
import br.com.ecommerce.backend.repository.CouponRepository;
import br.com.ecommerce.backend.repository.OrderRepository;
import br.com.ecommerce.backend.repository.ProductVariationRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

@Service
@RequiredArgsConstructor
public class OrderService {

    private final CheckoutService checkoutService;
    private final PaymentService paymentService;
    private final OrderRepository orderRepository;
    private final ProductVariationRepository productVariationRepository;
    private final CouponRepository couponRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional
    public Order place(User user, PlaceOrderRequest request) {
        CheckoutService.Checkout checkout =
                checkoutService.prepare(user, request.addressId(), request.shippingMethod());
        Cart cart = checkout.cart();

        reserveStock(cart);
        consumeCoupon(cart);

        PaymentResult payment = paymentService.charge(checkout.total(), request.payment());
        if (payment.status() == PaymentStatus.DECLINED) {
            throw new PaymentDeclinedException(payment.declineReason());
        }

        Order order = buildOrder(user, checkout, payment);

        cart.getItems().clear();
        cart.setCoupon(null);
        cart.setUpdatedAt(LocalDateTime.now());

        Order saved = orderRepository.save(order);
        eventPublisher.publishEvent(new OrderPlacedEvent(saved.getId()));
        return saved;
    }

    @Transactional(readOnly = true)
    public List<Order> list(User user) {
        return orderRepository.findByUserIdOrderByCreatedAtDescIdDesc(user.getId());
    }

    @Transactional(readOnly = true)
    public Order findOwned(User user, Long id) {
        return orderRepository.findByIdAndUserId(id, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with id: " + id));
    }

    @Transactional
    public Order cancel(User user, Long id) {
        Order order = orderRepository.findByIdAndUserIdForUpdate(id, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with id: " + id));

        cancelOrder(order, "Canceled by customer");
        return order;
    }

    @Transactional
    public Order updateStatus(Long id, OrderStatus target, String note) {
        Order order = orderRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with id: " + id));

        if (target == OrderStatus.CANCELED) {
            cancelOrder(order, note != null && !note.isBlank() ? note : "Canceled by operator");
        } else {
            changeStatus(order, target, note != null && !note.isBlank() ? note : "Status updated to " + target);
        }
        return order;
    }

    private void changeStatus(Order order, OrderStatus target, String note) {
        if (!order.getStatus().canTransitionTo(target)) {
            throw new InvalidStatusTransitionException(order.getStatus(), target);
        }

        order.setStatus(target);
        order.setUpdatedAt(LocalDateTime.now());
        order.addHistory(target, note);
        eventPublisher.publishEvent(new OrderStatusChangedEvent(order.getId(), target));
    }

    private void cancelOrder(Order order, String reason) {
        if (!order.getStatus().canTransitionTo(OrderStatus.CANCELED)) {
            throw new InvalidStatusTransitionException(order.getStatus(), OrderStatus.CANCELED);
        }

        order.getItems().stream()
                .sorted(Comparator.comparing(item -> item.getProductVariation().getId()))
                .forEach(item -> productVariationRepository.incrementStock(
                        item.getProductVariation().getId(), item.getQuantity()));

        if (order.getCouponCode() != null) {
            couponRepository.releaseUse(order.getCouponCode());
        }

        String refundId = paymentService.refund(order.getPaymentTransactionId(), order.getTotal());

        changeStatus(order, OrderStatus.CANCELED, reason + ". Refund issued (" + refundId + ")");
    }

    private void reserveStock(Cart cart) {
        cart.getItems().stream()
                .sorted(Comparator.comparing(item -> item.getProductVariation().getId()))
                .forEach(item -> {
                    ProductVariation variation = item.getProductVariation();
                    int updated = productVariationRepository.decrementStock(variation.getId(), item.getQuantity());

                    if (updated == 0) {
                        throw new InsufficientStockException(
                                "Insufficient stock for SKU " + variation.getSku() + ", please review your cart");
                    }
                });
    }

    private void consumeCoupon(Cart cart) {
        if (cart.getCoupon() == null) {
            return;
        }

        int updated = couponRepository.consumeUse(cart.getCoupon().getId());
        if (updated == 0) {
            throw new InvalidCouponException("Coupon usage limit reached");
        }
    }

    private Order buildOrder(User user, CheckoutService.Checkout checkout, PaymentResult payment) {
        Cart cart = checkout.cart();
        Address address = checkout.address();
        LocalDateTime now = LocalDateTime.now();

        Order order = new Order();
        order.setUser(user);
        order.setStatus(OrderStatus.PAID);
        order.setCouponCode(cart.getCoupon() == null ? null : cart.getCoupon().getCode());
        order.setSubtotal(checkout.subtotal());
        order.setDiscount(checkout.discount());
        order.setShippingMethod(checkout.shipping().method());
        order.setShippingPrice(checkout.shipping().price());
        order.setShippingDays(checkout.shipping().estimatedDays());
        order.setTotal(checkout.total());
        order.setShippingAddress(new ShippingAddress(
                address.getRecipient(), address.getCep(), address.getStreet(), address.getNumber(),
                address.getComplement(), address.getNeighborhood(), address.getCity(), address.getState()));
        order.setPaymentTransactionId(payment.transactionId());
        order.setPaymentCardBrand(payment.cardBrand());
        order.setPaymentCardLast4(payment.cardLast4());
        order.setCreatedAt(now);
        order.setUpdatedAt(now);

        cart.getItems().forEach(item -> order.addItem(toOrderItem(item)));

        order.addHistory(OrderStatus.PAID,
                "Payment approved (" + payment.cardBrand() + " ****" + payment.cardLast4() + ")");

        return order;
    }

    private OrderItem toOrderItem(CartItem cartItem) {
        ProductVariation variation = cartItem.getProductVariation();

        OrderItem item = new OrderItem();
        item.setProductVariation(variation);
        item.setProductName(variation.getProduct().getName());
        item.setSku(variation.getSku());
        item.setSize(variation.getSize());
        item.setColor(variation.getColor());
        item.setUnitPrice(variation.getPrice());
        item.setQuantity(cartItem.getQuantity());
        return item;
    }
}
