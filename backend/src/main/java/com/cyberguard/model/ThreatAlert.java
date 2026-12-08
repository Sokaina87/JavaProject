package com.cyberguard.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "threat_alerts")
public class ThreatAlert {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    private AttackCategory category;

    @Enumerated(EnumType.STRING)
    private RiskLevel severity;

    private int riskScore;

    @Enumerated(EnumType.STRING)
    private AlertStatus status = AlertStatus.NEW;

    /** Origine : EMAIL_ANALYZER, URL_CHECKER, NVD, MITRE, SYSTEM */
    private String source;
    private String mitreTechniqueId;
    private String relatedCveId;

    @Column(columnDefinition = "TEXT")
    private String recommendation;

    /** null = alerte globale visible par tous les clients */
    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    private User user;

    private LocalDateTime createdAt = LocalDateTime.now();
    private LocalDateTime updatedAt = LocalDateTime.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public AttackCategory getCategory() { return category; }
    public void setCategory(AttackCategory category) { this.category = category; }
    public RiskLevel getSeverity() { return severity; }
    public void setSeverity(RiskLevel severity) { this.severity = severity; }
    public int getRiskScore() { return riskScore; }
    public void setRiskScore(int riskScore) { this.riskScore = riskScore; }
    public AlertStatus getStatus() { return status; }
    public void setStatus(AlertStatus status) { this.status = status; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
    public String getMitreTechniqueId() { return mitreTechniqueId; }
    public void setMitreTechniqueId(String v) { this.mitreTechniqueId = v; }
    public String getRelatedCveId() { return relatedCveId; }
    public void setRelatedCveId(String relatedCveId) { this.relatedCveId = relatedCveId; }
    public String getRecommendation() { return recommendation; }
    public void setRecommendation(String recommendation) { this.recommendation = recommendation; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public boolean isGlobal() { return user == null; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }
}
