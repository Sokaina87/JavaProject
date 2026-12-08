package com.cyberguard.repository;

import com.cyberguard.model.RecommendationFeedback;
import com.cyberguard.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;

public interface RecommendationFeedbackRepository extends JpaRepository<RecommendationFeedback, Long> {
    List<RecommendationFeedback> findByUser(User user);
    Optional<RecommendationFeedback> findByUserAndRecKey(User user, String recKey);
    long countByStatus(RecommendationFeedback.Status status);

    @Transactional
    void deleteByUser(User user);
}
