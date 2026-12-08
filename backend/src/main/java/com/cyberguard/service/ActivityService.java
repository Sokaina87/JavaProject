package com.cyberguard.service;

import com.cyberguard.model.ActivityLog;
import com.cyberguard.model.User;
import com.cyberguard.repository.ActivityLogRepository;
import org.springframework.stereotype.Service;

@Service
public class ActivityService {
    private final ActivityLogRepository repo;

    public ActivityService(ActivityLogRepository repo) {
        this.repo = repo;
    }

    public void log(User user, String type, String description) {
        repo.save(new ActivityLog(user, type, description));
    }
}
