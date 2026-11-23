package br.com.ecommerce.backend.repository;

import br.com.ecommerce.backend.entity.ProductVariation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ProductVariationRepository extends JpaRepository<ProductVariation, Long> {

    Optional<ProductVariation> findBySku(String sku);

    boolean existsBySku(String sku);

    @Modifying(flushAutomatically = true)
    @Query("update ProductVariation v set v.stockQuantity = v.stockQuantity - :quantity "
            + "where v.id = :id and v.stockQuantity >= :quantity")
    int decrementStock(@Param("id") Long id, @Param("quantity") int quantity);

    @Modifying(flushAutomatically = true)
    @Query("update ProductVariation v set v.stockQuantity = v.stockQuantity + :quantity where v.id = :id")
    int incrementStock(@Param("id") Long id, @Param("quantity") int quantity);

    // Only what is on sale matters for a restock warning: an inactive product or variation is already hidden.
    @Query("""
            select v from ProductVariation v join fetch v.product p
            where v.active = true and p.active = true and v.stockQuantity <= :threshold
            order by v.stockQuantity asc, p.name asc, v.sku asc
            """)
    java.util.List<ProductVariation> findLowStock(@Param("threshold") int threshold,
                                                  org.springframework.data.domain.Pageable pageable);

    @Query("""
            select count(v) from ProductVariation v
            where v.active = true and v.product.active = true and v.stockQuantity <= :threshold
            """)
    long countLowStock(@Param("threshold") int threshold);

    @Query("select v.stockQuantity from ProductVariation v where v.id = :id")
    Optional<Integer> findStockById(@Param("id") Long id);
}
