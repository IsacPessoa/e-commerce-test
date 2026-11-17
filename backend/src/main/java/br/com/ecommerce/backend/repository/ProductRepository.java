package br.com.ecommerce.backend.repository;

import br.com.ecommerce.backend.entity.Product;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ProductRepository extends JpaRepository<Product, Long> {

    @EntityGraph(attributePaths = "variations")
    List<Product> findAllByOrderByIdAsc();

    @EntityGraph(attributePaths = "variations")
    List<Product> findByActiveTrueOrderByIdAsc();
}
