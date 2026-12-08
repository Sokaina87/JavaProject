package com.cyberguard.model;

import jakarta.persistence.*;
import java.time.LocalDateTime;

/** Retour de l'utilisateur sur une recommandation : appliquée (DONE) ou ignorée (DISMISSED). */
@Entity
@Table(name = "recommendation_feedback",
       uniqueConstraints = @UniqueConstraint(columnNames = {"user_id", "rec_key"}))
public class RecommendationFeedback {

    public enum Status { DONE, DISMISSED }

    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    private User user;

    @Column(name = "rec_key", nullable = false)
    private String recKey;

    /** Catégorie de la recommandation au moment du retour (statistiques admin). */
    private String category;

    private String title;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status;

    private LocalDateTime createdAt = LocalDateTime.now();

    protected RecommendationFeedback() {}

    public RecommendationFeedback(User user, String recKey, String category, String title, Status status) {
        this.user = user;
        this.recKey = recKey;
        this.category = category;
        this.title = title;
        this.status = status;
    }

    public Long getId() { return id; }
    public User getUser() { return user; }
    public String getRecKey() { return recKey; }
    public String getCategory() { return category; }
    public String getTitle() { return title; }
    public Status getStatus() { return status; }
    public void setStatus(Status status) { this.status = status; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }
}
