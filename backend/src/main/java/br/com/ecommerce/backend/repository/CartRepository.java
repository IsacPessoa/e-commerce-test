package br.com.ecommerce.backend.repository;

import br.com.ecommerce.backend.entity.Cart;
import br.com.ecommerce.backend.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface CartRepository extends JpaRepository<Cart, Long> {

    Optional<Cart> findByUser(User user);
}
