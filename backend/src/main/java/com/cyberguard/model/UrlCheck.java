package com.cyberguard.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "url_checks")
public class UrlCheck {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @JsonIgnore
    @ManyToOne(fetch = FetchType.LAZY)
    private User user;

    @Column(columnDefinition = "TEXT")
    private String url;
    private String domain;
    private int riskScore;

    /** SAFE, SUSPICIOUS, MALICIOUS */
    private String verdict;

    @Enumerated(EnumType.STRING)
    private RiskLevel riskLevel;

    /** Réputation : CLEAN, UNKNOWN, BLACKLISTED */
    private String reputation;
    private String reputationSource;
    private boolean https;

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "url_check_indicators")
    @Column(name = "indicator", columnDefinition = "TEXT")
    private List<String> indicators = new ArrayList<>();

    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "url_check_recommendations")
    @Column(name = "recommendation", columnDefinition = "TEXT")
    private List<String> recommendations = new ArrayList<>();

    private LocalDateTime createdAt = LocalDateTime.now();

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public String getUrl() { return url; }
    public void setUrl(String url) { this.url = url; }
    public String getDomain() { return domain; }
    public void setDomain(String domain) { this.domain = domain; }
    public int getRiskScore() { return riskScore; }
    public void setRiskScore(int riskScore) { this.riskScore = riskScore; }
    public String getVerdict() { return verdict; }
    public void setVerdict(String verdict) { this.verdict = verdict; }
    public RiskLevel getRiskLevel() { return riskLevel; }
    public void setRiskLevel(RiskLevel riskLevel) { this.riskLevel = riskLevel; }
    public String getReputation() { return reputation; }
    public void setReputation(String reputation) { this.reputation = reputation; }
    public String getReputationSource() { return reputationSource; }
    public void setReputationSource(String reputationSource) { this.reputationSource = reputationSource; }
    public boolean isHttps() { return https; }
    public void setHttps(boolean https) { this.https = https; }
    public List<String> getIndicators() { return indicators; }
    public void setIndicators(List<String> indicators) { this.indicators = indicators; }
    public List<String> getRecommendations() { return recommendations; }
    public void setRecommendations(List<String> recommendations) { this.recommendations = recommendations; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
