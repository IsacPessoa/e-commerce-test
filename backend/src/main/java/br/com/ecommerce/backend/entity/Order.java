package br.com.ecommerce.backend.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.BatchSize;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "orders")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Order {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "user_id")
    private User user;

    /** Contact of a visitor (no account); null when the order belongs to a user. */
    @Column(name = "guest_name")
    private String guestName;

    @Column(name = "guest_email")
    private String guestEmail;

    @Enumerated(EnumType.STRING)
    private OrderStatus status;

    @Column(name = "coupon_code")
    private String couponCode;

    private BigDecimal subtotal;

    private BigDecimal discount;

    @Enumerated(EnumType.STRING)
    @Column(name = "shipping_method")
    private ShippingMethod shippingMethod;

    @Column(name = "shipping_price")
    private BigDecimal shippingPrice;

    @Column(name = "shipping_days")
    private Integer shippingDays;

    private BigDecimal total;

    @Embedded
    private ShippingAddress shippingAddress;

    @Column(name = "carrier")
    private String carrier;

    @Column(name = "tracking_code")
    private String trackingCode;

    @Column(name = "tracking_url")
    private String trackingUrl;

    /** Reference of the payment at the provider (a Stripe PaymentIntent id, or a simulated one). */
    @Column(name = "payment_transaction_id")
    private String paymentTransactionId;

    @Column(name = "payment_provider")
    private String paymentProvider;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_method")
    private PaymentMethod paymentMethod;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_status")
    private PaymentStatus paymentStatus;

    /** "Pix copia e cola" while the payment is pending. */
    @Column(name = "payment_pix_code")
    private String paymentPixCode;

    /** What the browser needs to confirm a card with the provider; dropped as soon as the payment settles. */
    @Column(name = "payment_client_secret")
    private String paymentClientSecret;

    /** Last reason a card attempt was refused, so the customer can try again. */
    @Column(name = "payment_failure")
    private String paymentFailure;

    /** An order that is still waiting is canceled after this moment. */
    @Column(name = "payment_expires_at")
    private LocalDateTime paymentExpiresAt;

    @Column(name = "payment_card_brand")
    private String paymentCardBrand;

    @Column(name = "payment_card_last4")
    private String paymentCardLast4;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    @BatchSize(size = 50)
    private List<OrderItem> items = new ArrayList<>();

    @OneToMany(mappedBy = "order", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("createdAt ASC, id ASC")
    private List<OrderStatusHistory> history = new ArrayList<>();

    public boolean isAwaitingPayment() {
        return status == OrderStatus.AWAITING_PAYMENT;
    }

    public boolean isGuest() {
        return user == null;
    }

    /** Who to write to: the account holder, or the visitor's typed e-mail. */
    public String contactEmail() {
        return user != null ? user.getEmail() : guestEmail;
    }

    public String contactName() {
        return user != null ? user.getName() : guestName;
    }

    public void addItem(OrderItem item) {
        items.add(item);
        item.setOrder(this);
    }

    public void addHistory(OrderStatus status, String note) {
        OrderStatusHistory entry = new OrderStatusHistory();
        entry.setStatus(status);
        entry.setNote(note);
        entry.setCreatedAt(LocalDateTime.now());
        entry.setOrder(this);
        history.add(entry);
    }
}
