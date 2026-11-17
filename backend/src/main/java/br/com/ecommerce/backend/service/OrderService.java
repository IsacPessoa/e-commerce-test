package br.com.ecommerce.backend.service;

import br.com.ecommerce.backend.dto.GuestContact;
import br.com.ecommerce.backend.dto.PaymentResult;
import br.com.ecommerce.backend.dto.PlaceOrderRequest;
import br.com.ecommerce.backend.entity.Cart;
import br.com.ecommerce.backend.entity.CartItem;
import br.com.ecommerce.backend.entity.Order;
import br.com.ecommerce.backend.entity.OrderItem;
import br.com.ecommerce.backend.entity.OrderStatus;
import br.com.ecommerce.backend.entity.PaymentStatus;
import br.com.ecommerce.backend.entity.ProductVariation;
import br.com.ecommerce.backend.entity.ShippingAddress;
import br.com.ecommerce.backend.entity.StockMovement;
import br.com.ecommerce.backend.entity.StockReason;
import br.com.ecommerce.backend.entity.User;
import br.com.ecommerce.backend.event.OrderPlacedEvent;
import br.com.ecommerce.backend.event.OrderStatusChangedEvent;
import br.com.ecommerce.backend.exception.BadRequestException;
import br.com.ecommerce.backend.exception.InvalidCouponException;
import br.com.ecommerce.backend.exception.InvalidStatusTransitionException;
import br.com.ecommerce.backend.exception.PaymentDeclinedException;
import br.com.ecommerce.backend.exception.ResourceNotFoundException;
import br.com.ecommerce.backend.repository.CouponRepository;
import br.com.ecommerce.backend.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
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
    private final StockService stockService;
    private final CouponRepository couponRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final OrderAccessTokens accessTokens;

    /** Places an order for a logged-in customer (saved address) or for a visitor (typed address + contact). */
    @Transactional
    public Order place(CartOwner owner, PlaceOrderRequest request) {
        User user = owner.user();
        GuestContact guest = null;
        CheckoutService.Checkout checkout;

        if (user != null) {
            if (request.addressId() == null) {
                throw new BadRequestException("addressId is required");
            }
            checkout = checkoutService.prepareForUser(user, request.addressId(), request.shippingMethod());
        } else {
            if (request.address() == null || request.guest() == null) {
                throw new BadRequestException("Without an account, send address and guest (name and e-mail)");
            }
            guest = request.guest();
            checkout = checkoutService.prepareForGuest(
                    owner, AddressService.snapshotOf(request.address()), request.shippingMethod());
        }
        Cart cart = checkout.cart();

        List<StockMovement> saleMovements = reserveStock(cart, user);
        consumeCoupon(cart);

        PaymentResult payment = paymentService.charge(checkout.total(), request.payment());
        if (payment.status() == PaymentStatus.DECLINED) {
            throw new PaymentDeclinedException(payment.declineReason());
        }

        Order order = buildOrder(user, guest, checkout, payment);

        cart.getItems().clear();
        cart.setCoupon(null);
        cart.setUpdatedAt(LocalDateTime.now());

        Order saved = orderRepository.save(order);
        saleMovements.forEach(movement -> movement.setOrder(saved));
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

    @Transactional(readOnly = true)
    public Page<Order> listAll(OrderStatus status, int page, int size) {
        Pageable pageable = PageRequest.of(page, size, Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id")));
        return status == null ? orderRepository.findAllBy(pageable) : orderRepository.findByStatus(status, pageable);
    }

    @Transactional(readOnly = true)
    public Order findAny(Long id) {
        return orderRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with id: " + id));
    }

    /** A visitor follows (and may cancel) their order with the signed link they received. */
    @Transactional(readOnly = true)
    public Order findByAccessToken(String token) {
        return orderRepository.findById(guestOrderId(token))
                .filter(Order::isGuest)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));
    }

    @Transactional
    public Order cancelByAccessToken(String token) {
        Order order = orderRepository.findByIdForUpdate(guestOrderId(token))
                .filter(Order::isGuest)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found"));

        cancelOrder(order, "Canceled by customer", null);
        return order;
    }

    private Long guestOrderId(String token) {
        // Same answer for malformed, forged and unknown tokens: nothing to learn by probing.
        return accessTokens.verify(token).orElseThrow(() -> new ResourceNotFoundException("Order not found"));
    }

    @Transactional
    public Order cancel(User user, Long id) {
        Order order = orderRepository.findByIdAndUserIdForUpdate(id, user.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with id: " + id));

        cancelOrder(order, "Canceled by customer", user);
        return order;
    }

    @Transactional
    public Order updateStatus(User actor, Long id, OrderStatus target, String note) {
        Order order = orderRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with id: " + id));

        if (target == OrderStatus.CANCELED) {
            cancelOrder(order, note != null && !note.isBlank() ? note : "Canceled by an administrator", actor);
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

    private void cancelOrder(Order order, String reason, User actor) {
        if (!order.getStatus().canTransitionTo(OrderStatus.CANCELED)) {
            throw new InvalidStatusTransitionException(order.getStatus(), OrderStatus.CANCELED);
        }

        order.getItems().stream()
                .sorted(Comparator.comparing(item -> item.getProductVariation().getId()))
                .forEach(item -> stockService.apply(
                        item.getProductVariation(), item.getQuantity(), StockReason.CANCELLATION, null, order, actor));

        if (order.getCouponCode() != null) {
            couponRepository.releaseUse(order.getCouponCode());
        }

        String refundId = paymentService.refund(order.getPaymentTransactionId(), order.getTotal());

        changeStatus(order, OrderStatus.CANCELED, reason + ". Refund issued (" + refundId + ")");
    }

    private List<StockMovement> reserveStock(Cart cart, User user) {
        return cart.getItems().stream()
                .sorted(Comparator.comparing(item -> item.getProductVariation().getId()))
                .map(item -> stockService.apply(
                        item.getProductVariation(), -item.getQuantity(), StockReason.SALE, null, null, user))
                .toList();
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

    private Order buildOrder(User user, GuestContact guest, CheckoutService.Checkout checkout, PaymentResult payment) {
        Cart cart = checkout.cart();
        ShippingAddress destination = checkout.destination();
        LocalDateTime now = LocalDateTime.now();

        Order order = new Order();
        order.setUser(user);
        if (guest != null) {
            order.setGuestName(guest.name().trim());
            order.setGuestEmail(guest.email().trim().toLowerCase());
        }
        order.setStatus(OrderStatus.PAID);
        order.setCouponCode(cart.getCoupon() == null ? null : cart.getCoupon().getCode());
        order.setSubtotal(checkout.subtotal());
        order.setDiscount(checkout.discount());
        order.setShippingMethod(checkout.shipping().method());
        order.setShippingPrice(checkout.shipping().price());
        order.setShippingDays(checkout.shipping().estimatedDays());
        order.setTotal(checkout.total());
        order.setShippingAddress(destination);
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
