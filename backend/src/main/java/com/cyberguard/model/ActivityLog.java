package com.cyberguard.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "activity_logs")
public class ActivityLog {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    private User user;

    private String userEmail;

    /** LOGIN, REGISTER, EMAIL_ANALYSIS, URL_CHECK, PROFILE_UPDATE, PASSWORD_CHANGE, ALERT_UPDATE, ADMIN_ACTION, DATA_SYNC */
    private String type;

    @Column(columnDefinition = "TEXT")
    private String description;

    private LocalDateTime createdAt = LocalDateTime.now();

    public ActivityLog() {}
    public ActivityLog(User user, String type, String description) {
        this.user = user;
        this.userEmail = user != null ? user.getEmail() : "system";
        this.type = type;
        this.description = description;
    }

    public Long getId() { return id; }
    public User getUser() { return user; }
    public String getUserEmail() { return userEmail; }
    public String getType() { return type; }
    public String getDescription() { return description; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
