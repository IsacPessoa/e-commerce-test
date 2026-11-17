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

    @Query("select v.stockQuantity from ProductVariation v where v.id = :id")
    Optional<Integer> findStockById(@Param("id") Long id);
}
