package br.com.ecommerce.backend.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.Set;

@Entity
@Table(name = "promotions")
@Getter
@Setter
@NoArgsConstructor
public class Promotion {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);
    private static final BigDecimal MIN_PRICE = new BigDecimal("0.01");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String name;

    @Column(name = "discount_percent")
    private BigDecimal discountPercent;

    @Column(name = "starts_at")
    private LocalDateTime startsAt;

    @Column(name = "ends_at")
    private LocalDateTime endsAt;

    private Boolean active;

    private String category;

    @Column(name = "created_at")
    private LocalDateTime createdAt;

    @ManyToMany
    @JoinTable(name = "promotion_products",
            joinColumns = @JoinColumn(name = "promotion_id"),
            inverseJoinColumns = @JoinColumn(name = "product_id"))
    private Set<Product> products = new HashSet<>();

    public PromotionStatus status(LocalDateTime now) {
        if (!Boolean.TRUE.equals(active)) {
            return PromotionStatus.INACTIVE;
        }
        if (startsAt != null && now.isBefore(startsAt)) {
            return PromotionStatus.SCHEDULED;
        }
        if (endsAt != null && !now.isBefore(endsAt)) {
            return PromotionStatus.ENDED;
        }
        return PromotionStatus.ACTIVE;
    }

    /** The product is picked by id, or belongs to the promotion's category (compared ignoring case and spaces). */
    public boolean covers(Product product) {
        if (products.stream().anyMatch(p -> p.getId().equals(product.getId()))) {
            return true;
        }
        return category != null && product.getCategory() != null
                && category.trim().equalsIgnoreCase(product.getCategory().trim());
    }

    /** List price minus the percentage, to the cent. Never below one cent. */
    public BigDecimal apply(BigDecimal listPrice) {
        BigDecimal factor = HUNDRED.subtract(discountPercent).divide(HUNDRED, 6, RoundingMode.HALF_UP);
        return listPrice.multiply(factor).setScale(2, RoundingMode.HALF_UP).max(MIN_PRICE).min(listPrice);
    }
}
