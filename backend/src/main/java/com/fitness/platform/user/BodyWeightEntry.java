package com.fitness.platform.user;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "body_weight_entries")
public class BodyWeightEntry {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @Column(name = "weight_kg", nullable = false, precision = 5, scale = 2)
    private BigDecimal weightKg;

    @Column(name = "measured_on", nullable = false)
    private LocalDate measuredOn;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected BodyWeightEntry() {
    }

    public BodyWeightEntry(User user, BigDecimal weightKg, LocalDate measuredOn) {
        this.user = user;
        this.weightKg = weightKg;
        this.measuredOn = measuredOn;
    }

    public void updateWeight(BigDecimal weightKg) {
        this.weightKg = weightKg;
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now();
    }

    public Long getId() { return id; }
    public BigDecimal getWeightKg() { return weightKg; }
    public LocalDate getMeasuredOn() { return measuredOn; }
}
