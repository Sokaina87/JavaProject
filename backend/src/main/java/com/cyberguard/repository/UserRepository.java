package com.cyberguard.repository;

import com.cyberguard.model.Role;
import com.cyberguard.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmailIgnoreCase(String email);
    boolean existsByEmailIgnoreCase(String email);
    long countByRole(Role role);
    long countByEnabled(boolean enabled);
    long countByCreatedAtAfter(LocalDateTime date);
    List<User> findAllByOrderByCreatedAtDesc();
}
