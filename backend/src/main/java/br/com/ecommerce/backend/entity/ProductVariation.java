package br.com.ecommerce.backend.entity;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(name = "product_variations")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class ProductVariation {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String sku;

    private String size;

    private String color;

    private BigDecimal price;

    @Column(name = "stock_quantity")
    private Integer stockQuantity;

    private Boolean active;

    @ManyToOne
    @JoinColumn(name = "product_id")
    private Product product;

}
