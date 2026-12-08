package com.cyberguard.repository;

import com.cyberguard.model.*;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;

public interface ThreatAlertRepository extends JpaRepository<ThreatAlert, Long> {

    @Query("SELECT a FROM ThreatAlert a WHERE a.user = :user OR a.user IS NULL ORDER BY a.createdAt DESC")
    List<ThreatAlert> findVisibleTo(@Param("user") User user);

    List<ThreatAlert> findAllByOrderByCreatedAtDesc();
    long countByStatus(AlertStatus status);
    long countBySeverity(RiskLevel severity);
    void deleteByUser(User user);
}
