package com.fitness.platform.program;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;

@Entity
@Table(name = "workout_programs")
public class WorkoutProgram {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 180)
    private String title;

    @Column(nullable = false, columnDefinition = "text")
    private String description;

    @Column(name = "cover_url", length = 2048)
    private String coverUrl;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(nullable = false, columnDefinition = "difficulty")
    private Difficulty difficulty;

    @Column(name = "duration_weeks", nullable = false)
    private short durationWeeks;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "access_type", nullable = false, columnDefinition = "access_type")
    private AccessType accessType;

    @Column(name = "price_stars", nullable = false)
    private int priceStars;

    @Column(nullable = false)
    private boolean published;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected WorkoutProgram() {
    }

    public WorkoutProgram(String title, String description, String coverUrl, Difficulty difficulty,
                          short durationWeeks, AccessType accessType, int priceStars, boolean published) {
        this.title = title;
        this.description = description;
        this.coverUrl = coverUrl;
        this.difficulty = difficulty;
        this.durationWeeks = durationWeeks;
        this.accessType = accessType;
        this.priceStars = priceStars;
        this.published = published;
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        createdAt = now;
        updatedAt = now;
    }

    @PreUpdate
    void onUpdate() {
        updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public String getCoverUrl() { return coverUrl; }
    public Difficulty getDifficulty() { return difficulty; }
    public short getDurationWeeks() { return durationWeeks; }
    public AccessType getAccessType() { return accessType; }
    public int getPriceStars() { return priceStars; }
    public boolean isPublished() { return published; }

    public void update(String title, String description, String coverUrl, Difficulty difficulty,
                       short durationWeeks, AccessType accessType, int priceStars, boolean published) {
        this.title = title;
        this.description = description;
        this.coverUrl = coverUrl;
        this.difficulty = difficulty;
        this.durationWeeks = durationWeeks;
        this.accessType = accessType;
        this.priceStars = priceStars;
        this.published = published;
    }

    public void archive() {
        this.published = false;
    }
}
