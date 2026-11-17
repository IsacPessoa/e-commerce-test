package br.com.ecommerce.backend.repository;

import br.com.ecommerce.backend.entity.Product;
import org.springframework.data.jpa.repository.EntityGraph;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ProductRepository extends JpaRepository<Product, Long> {

    @EntityGraph(attributePaths = "variations")
    List<Product> findAllByOrderByIdAsc();

    @EntityGraph(attributePaths = "variations")
    List<Product> findByActiveTrueOrderByIdAsc();

    /** Row lock: serializes concurrent photo changes so the 8-photo limit and positions stay consistent. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Product p where p.id = :id")
    Optional<Product> findByIdForUpdate(@Param("id") Long id);
}
