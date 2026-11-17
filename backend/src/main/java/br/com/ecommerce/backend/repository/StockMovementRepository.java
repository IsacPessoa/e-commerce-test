package br.com.ecommerce.backend.repository;

import br.com.ecommerce.backend.entity.StockMovement;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface StockMovementRepository extends JpaRepository<StockMovement, Long> {

    List<StockMovement> findTop100ByProductVariationIdOrderByIdDesc(Long variationId);
}
