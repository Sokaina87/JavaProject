package com.cyberguard.repository;

import com.cyberguard.model.BlacklistedDomain;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.Optional;

public interface BlacklistedDomainRepository extends JpaRepository<BlacklistedDomain, Long> {
    Optional<BlacklistedDomain> findByDomainIgnoreCase(String domain);
    boolean existsByDomainIgnoreCase(String domain);
}
