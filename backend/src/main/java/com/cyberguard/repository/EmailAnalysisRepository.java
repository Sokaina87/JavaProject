package com.cyberguard.repository;

import com.cyberguard.model.EmailAnalysis;
import com.cyberguard.model.RiskLevel;
import com.cyberguard.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface EmailAnalysisRepository extends JpaRepository<EmailAnalysis, Long> {
    List<EmailAnalysis> findByUserOrderByCreatedAtDesc(User user);
    Optional<EmailAnalysis> findByIdAndUser(Long id, User user);
    long countByUser(User user);
    long countByUserAndRiskLevelIn(User user, List<RiskLevel> levels);
    long countByRiskLevelIn(List<RiskLevel> levels);
    long countByCreatedAtAfter(LocalDateTime date);
    List<EmailAnalysis> findByCreatedAtAfter(LocalDateTime date);
    void deleteByUser(User user);
}
