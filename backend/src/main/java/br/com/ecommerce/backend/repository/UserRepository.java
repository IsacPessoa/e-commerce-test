package br.com.ecommerce.backend.repository;

import br.com.ecommerce.backend.entity.User;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {

    Optional<User> findByEmail(String email);

    boolean existsByEmail(String email);

    long countByRoleAndCreatedAtGreaterThanEqualAndCreatedAtLessThan(
            br.com.ecommerce.backend.entity.Role role, java.time.LocalDateTime from, java.time.LocalDateTime to);

}
