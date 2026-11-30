package br.com.ecommerce.backend.service;

import br.com.ecommerce.backend.dto.GuestContact;
import br.com.ecommerce.backend.client.PaymentGateway;
import br.com.ecommerce.backend.dto.UpdateOrderStatusRequest;
import br.com.ecommerce.backend.dto.UpdateTrackingRequest;
import br.com.ecommerce.backend.dto.PlaceOrderRequest;
import br.com.ecommerce.backend.entity.Cart;
import br.com.ecommerce.backend.entity.CartItem;
import br.com.ecommerce.backend.entity.Order;
import br.com.ecommerce.backend.entity.OrderItem;
import br.com.ecommerce.backend.entity.OrderStatus;
import br.com.ecommerce.backend.entity.PaymentMethod;
import br.com.ecommerce.backend.entity.PaymentStatus;
import br.com.ecommerce.backend.entity.ProductVariation;
import br.com.ecommerce.backend.entity.ShippingAddress;
import br.com.ecommerce.backend.entity.StockMovement;
import br.com.ecommerce.backend.entity.StockReason;
import br.com.ecommerce.backend.entity.User;
import br.com.ecommerce.backend.event.OrderAwaitingPaymentEvent;
import br.com.ecommerce.backend.event.OrderPlacedEvent;
import br.com.ecommerce.backend.event.OrderStatusChangedEvent;
import br.com.ecommerce.backend.exception.BadRequestException;
import br.com.ecommerce.backend.exception.ConflictException;
import br.com.ecommerce.backend.exception.InvalidCouponException;
import br.com.ecommerce.backend.exception.InvalidStatusTransitionException;
import br.com.ecommerce.backend.exception.PaymentDeclinedException;
import br.com.ecommerce.backend.exception.ResourceNotFoundException;
import br.com.ecommerce.backend.repository.CouponRepository;
import br.com.ecommerce.backend.repository.OrderRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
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

    @Value("${app.shipping.correios-tracking-url}")
    private String correiosTrackingUrl;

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

        // Never charge a different amount than the one shown: a promotion may have ended in the meantime.
        if (request.expectedTotal() != null && request.expectedTotal().compareTo(checkout.total()) != 0) {
            throw new ConflictException("Prices changed while you were checking out. Review the new total and try again");
        }

        List<StockMovement> saleMovements = reserveStock(cart, user);
        consumeCoupon(cart);

        // The order exists *before* the provider is called: the payment refers to it, and the provider's
        // notification must find it. If anything below fails, the whole transaction (stock included) rolls back.
        PaymentMethod method = request.payment().methodOrDefault();
        Order order = buildOrder(user, guest, checkout, method);
        Order saved = orderRepository.saveAndFlush(order);

        PaymentGateway.Intent intent = paymentService.start(saved, request.payment());
        if (intent.outcome() == PaymentGateway.Outcome.DECLINED) {
            throw new PaymentDeclinedException(intent.declineReason());
        }
        saved.setPaymentTransactionId(intent.reference());

        if (intent.outcome() == PaymentGateway.Outcome.SUCCEEDED) {
            settlePaid(saved, intent.card());
        } else {
            saved.setPaymentClientSecret(intent.clientSecret());
            saved.setPaymentPixCode(intent.pixCode());
            saved.addHistory(OrderStatus.AWAITING_PAYMENT, "Waiting for payment (" + method + ")");
            eventPublisher.publishEvent(new OrderAwaitingPaymentEvent(saved.getId()));
        }

        cart.getItems().clear();
        cart.setCoupon(null);
        cart.setUpdatedAt(LocalDateTime.now());

        saleMovements.forEach(movement -> movement.setOrder(saved));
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
    public Order updateStatus(User actor, Long id, UpdateOrderStatusRequest request) {
        OrderStatus target = request.status();
        if (target == OrderStatus.PAID) {
            throw new BadRequestException("Payments are confirmed by the payment provider, not by hand");
        }
        String note = request.note();
        boolean hasTracking = notBlank(request.carrier()) || notBlank(request.trackingCode())
                || notBlank(request.trackingUrl());

        if (hasTracking && target != OrderStatus.SHIPPED) {
            throw new BadRequestException("Carrier and tracking code only go with the status SHIPPED");
        }
        // Dispatching without saying how to follow the package is useless to the customer: require it.
        TrackingInfo tracking = target == OrderStatus.SHIPPED
                ? TrackingInfo.of(request.carrier(), request.trackingCode(), request.trackingUrl(), correiosTrackingUrl)
                : null;

        Order order = orderRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with id: " + id));

        if (target == OrderStatus.CANCELED) {
            cancelOrder(order, notBlank(note) ? note : "Canceled by an administrator", actor);
        } else if (tracking != null) {
            changeStatus(order, target, notBlank(note) ? note
                    : "Shipped with " + tracking.carrier() + ". Tracking code: " + tracking.code());
            applyTracking(order, tracking);
        } else {
            changeStatus(order, target, notBlank(note) ? note : "Status updated to " + target);
        }
        return order;
    }

    /** Corrects the shipment data while the package is still on its way. */
    @Transactional
    public Order updateTracking(Long id, UpdateTrackingRequest request) {
        TrackingInfo tracking = TrackingInfo.of(
                request.carrier(), request.trackingCode(), request.trackingUrl(), correiosTrackingUrl);

        Order order = orderRepository.findByIdForUpdate(id)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found with id: " + id));
        if (order.getStatus() != OrderStatus.SHIPPED) {
            throw new ConflictException("Tracking can only be changed while the order is shipped");
        }

        applyTracking(order, tracking);
        order.setUpdatedAt(LocalDateTime.now());
        order.addHistory(OrderStatus.SHIPPED, "Tracking updated: " + tracking.carrier() + " " + tracking.code());
        return order;
    }

    private void applyTracking(Order order, TrackingInfo tracking) {
        order.setCarrier(tracking.carrier());
        order.setTrackingCode(tracking.code());
        order.setTrackingUrl(tracking.url());
    }

    private static boolean notBlank(String value) {
        return value != null && !value.isBlank();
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

        String note;
        if (order.isAwaitingPayment()) {
            // Nothing was paid, so there is nothing to return: just stop the provider from accepting it later.
            paymentService.cancel(order.getPaymentTransactionId());
            order.setPaymentStatus(PaymentStatus.CANCELED);
            note = reason;
        } else {
            String refundId = paymentService.refund(order.getPaymentTransactionId(), order.getTotal());
            order.setPaymentStatus(PaymentStatus.REFUNDED);
            note = reason + ". Refund issued (" + refundId + ")";
        }
        order.setPaymentClientSecret(null);
        order.setPaymentPixCode(null);
        order.setPaymentExpiresAt(null);

        changeStatus(order, OrderStatus.CANCELED, note);
    }

    // ---- payment results (called by PaymentEvents and PaymentExpiryJob, never by a customer) ----------------------

    /** The provider confirmed the money. Package-private: only the payment code may move an order to PAID. */
    void settlePaid(Order order, PaymentGateway.CardDetails card) {
        order.setStatus(OrderStatus.PAID);
        order.setPaymentStatus(PaymentStatus.PAID);
        order.setPaymentClientSecret(null);
        order.setPaymentPixCode(null);
        order.setPaymentExpiresAt(null);
        order.setPaymentFailure(null);
        order.setUpdatedAt(LocalDateTime.now());

        String how = "Pix";
        if (order.getPaymentMethod() == PaymentMethod.CARD) {
            order.setPaymentCardBrand(card == null ? null : card.brand());
            order.setPaymentCardLast4(card == null ? null : card.last4());
            how = card == null ? "card" : card.brand() + " ****" + card.last4();
        }
        order.addHistory(OrderStatus.PAID, "Payment approved (" + how + ")");
        eventPublisher.publishEvent(new OrderPlacedEvent(order.getId()));
    }

    /** The customer tried a card and it was refused. The order keeps waiting so they can try again. */
    void recordPaymentFailure(Order order, String reason) {
        order.setPaymentFailure(reason);
        order.setUpdatedAt(LocalDateTime.now());
        order.addHistory(OrderStatus.AWAITING_PAYMENT, "Payment attempt failed: " + reason);
    }

    /** Gives an unpaid order back its stock and coupon. */
    void cancelUnpaid(Order order, String reason) {
        cancelOrder(order, reason, null);
    }

    /** Called by the expiry job for each order whose payment window has closed. */
    @Transactional
    public void expireIfUnpaid(Long id) {
        Order order = orderRepository.findByIdForUpdate(id).orElse(null);
        // Re-checked under the lock: the customer may have paid between the job's query and now.
        if (order == null || !order.isAwaitingPayment() || order.getPaymentExpiresAt() == null
                || order.getPaymentExpiresAt().isAfter(LocalDateTime.now())) {
            return;
        }
        cancelOrder(order, "Payment not received in time", null);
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

    private Order buildOrder(User user, GuestContact guest, CheckoutService.Checkout checkout, PaymentMethod method) {
        Cart cart = checkout.cart();
        ShippingAddress destination = checkout.destination();
        LocalDateTime now = LocalDateTime.now();

        Order order = new Order();
        order.setUser(user);
        if (guest != null) {
            order.setGuestName(guest.name().trim());
            order.setGuestEmail(guest.email().trim().toLowerCase());
        }
        order.setStatus(OrderStatus.AWAITING_PAYMENT);
        order.setCouponCode(cart.getCoupon() == null ? null : cart.getCoupon().getCode());
        order.setSubtotal(checkout.subtotal());
        order.setDiscount(checkout.discount());
        order.setShippingMethod(checkout.shipping().method());
        order.setShippingPrice(checkout.shipping().price());
        order.setShippingDays(checkout.shipping().estimatedDays());
        order.setTotal(checkout.total());
        order.setShippingAddress(destination);
        order.setPaymentProvider(paymentService.provider());
        order.setPaymentMethod(method);
        order.setPaymentStatus(PaymentStatus.PENDING);
        order.setPaymentExpiresAt(paymentService.expiryFrom(now));
        order.setCreatedAt(now);
        order.setUpdatedAt(now);

        cart.getItems().forEach(item -> order.addItem(toOrderItem(item, checkout.pricing())));

        return order;
    }

    private OrderItem toOrderItem(CartItem cartItem, Pricing pricing) {
        ProductVariation variation = cartItem.getProductVariation();
        Pricing.Price price = pricing.priceOf(variation);

        OrderItem item = new OrderItem();
        item.setProductVariation(variation);
        item.setProductName(variation.getProduct().getName());
        item.setSku(variation.getSku());
        item.setSize(variation.getSize());
        item.setColor(variation.getColor());
        // Both prices are frozen: what it costs normally, and what this customer was charged.
        item.setUnitPrice(price.sale());
        item.setListPrice(price.list());
        item.setPromotionName(price.promotion() == null ? null : price.promotion().getName());
        item.setQuantity(cartItem.getQuantity());
        return item;
    }
}
