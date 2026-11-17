package br.com.ecommerce.backend.repository;

import br.com.ecommerce.backend.entity.Order;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OrderRepository extends JpaRepository<Order, Long> {
}
