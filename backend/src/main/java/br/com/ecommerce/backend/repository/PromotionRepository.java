package br.com.ecommerce.backend.repository;

import br.com.ecommerce.backend.entity.Promotion;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface PromotionRepository extends JpaRepository<Promotion, Long> {

    @EntityGraph(attributePaths = "products")
    @Query("""
            select p from Promotion p
            where p.active = true
              and (p.startsAt is null or p.startsAt <= :now)
              and (p.endsAt is null or p.endsAt > :now)
            """)
    List<Promotion> findRunningAt(@Param("now") LocalDateTime now);

    @EntityGraph(attributePaths = "products")
    List<Promotion> findAllByOrderByIdDesc();
}
