package com.cyberguard.model;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "data_sources")
public class DataSource {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    /** NVD, PHISHTANK, MITRE, CUSTOM */
    @Column(nullable = false)
    private String type;

    private String url;

    @JsonProperty(access = JsonProperty.Access.WRITE_ONLY)
    private String apiKey;

    @Column(columnDefinition = "TEXT")
    private String description;

    private boolean enabled = true;
    private int syncIntervalHours = 24;
    private LocalDateTime lastSync;

    /** ACTIVE, ERROR, DISABLED, NEVER_SYNCED, SYNCING */
    private String status = "NEVER_SYNCED";

    @Column(columnDefinition = "TEXT")
    private String lastMessage;

    private long recordsCount;
    private LocalDateTime createdAt = LocalDateTime.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getType() { return type; }
    public void setType(String type) { this.type = type; }
    public String getUrl() { return url; }
    public void setUrl(String url) { this.url = url; }
    public String getApiKey() { return apiKey; }
    public void setApiKey(String apiKey) { this.apiKey = apiKey; }
    public boolean isHasApiKey() { return apiKey != null && !apiKey.isBlank(); }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public int getSyncIntervalHours() { return syncIntervalHours; }
    public void setSyncIntervalHours(int v) { this.syncIntervalHours = v; }
    public LocalDateTime getLastSync() { return lastSync; }
    public void setLastSync(LocalDateTime lastSync) { this.lastSync = lastSync; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getLastMessage() { return lastMessage; }
    public void setLastMessage(String lastMessage) { this.lastMessage = lastMessage; }
    public long getRecordsCount() { return recordsCount; }
    public void setRecordsCount(long recordsCount) { this.recordsCount = recordsCount; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
