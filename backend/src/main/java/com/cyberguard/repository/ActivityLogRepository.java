package com.cyberguard.repository;

import com.cyberguard.model.ActivityLog;
import com.cyberguard.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import java.time.LocalDateTime;
import java.util.List;

public interface ActivityLogRepository extends JpaRepository<ActivityLog, Long> {
    List<ActivityLog> findTop10ByUserOrderByCreatedAtDesc(User user);
    List<ActivityLog> findTop20ByOrderByCreatedAtDesc();
    List<ActivityLog> findTop15ByTypeInOrderByCreatedAtDesc(List<String> types);
    List<ActivityLog> findTop10ByUserAndTypeInOrderByCreatedAtDesc(User user, List<String> types);
    long countByTypeAndCreatedAtBetween(String type, LocalDateTime start, LocalDateTime end);
    void deleteByUser(User user);
}
