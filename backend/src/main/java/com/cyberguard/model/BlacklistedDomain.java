package com.cyberguard.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "blacklisted_domains")
public class BlacklistedDomain {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String domain;

    private String source;
    private String threatType;
    private LocalDateTime addedAt = LocalDateTime.now();

    public BlacklistedDomain() {}
    public BlacklistedDomain(String domain, String source, String threatType) {
        this.domain = domain; this.source = source; this.threatType = threatType;
    }

    public Long getId() { return id; }
    public String getDomain() { return domain; }
    public void setDomain(String domain) { this.domain = domain; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
    public String getThreatType() { return threatType; }
    public void setThreatType(String threatType) { this.threatType = threatType; }
    public LocalDateTime getAddedAt() { return addedAt; }
}
