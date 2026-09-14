package br.com.ecommerce.backend.repository;

import br.com.ecommerce.backend.entity.ProductVariation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ProductVariationRepository extends JpaRepository<ProductVariation, Long> {

    Optional<ProductVariation> findBySku(String sku);

}
