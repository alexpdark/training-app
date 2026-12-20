package com.fitness.platform.user;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.MapsId;
import jakarta.persistence.OneToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;

@Entity
@Table(name = "user_profiles")
public class UserProfile {
    @Id
    private Long userId;

    @OneToOne
    @MapsId
    @JoinColumn(name = "user_id")
    private User user;

    @Column(nullable = false, length = 120)
    private String name;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(nullable = false, columnDefinition = "gender")
    private Gender gender;

    @Column(nullable = false)
    private short age;

    @Column(name = "height_cm", nullable = false)
    private short heightCm;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "training_goal", nullable = false, columnDefinition = "training_goal")
    private TrainingGoal trainingGoal;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(name = "fitness_level", nullable = false, columnDefinition = "fitness_level")
    private FitnessLevel fitnessLevel;

    @Column(nullable = false, length = 64)
    private String timezone = "UTC";

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected UserProfile() {
    }

    public UserProfile(User user, String name, Gender gender, short age, short heightCm,
                       TrainingGoal trainingGoal, FitnessLevel fitnessLevel) {
        this(user, name, gender, age, heightCm, trainingGoal, fitnessLevel, "UTC");
    }

    public UserProfile(User user, String name, Gender gender, short age, short heightCm,
                       TrainingGoal trainingGoal, FitnessLevel fitnessLevel, String timezone) {
        this.user = user;
        this.name = name;
        this.gender = gender;
        this.age = age;
        this.heightCm = heightCm;
        this.trainingGoal = trainingGoal;
        this.fitnessLevel = fitnessLevel;
        this.timezone = timezone == null ? "UTC" : timezone;
    }

    public void update(String name, Gender gender, short age, short heightCm,
                       TrainingGoal trainingGoal, FitnessLevel fitnessLevel) {
        update(name, gender, age, heightCm, trainingGoal, fitnessLevel, this.timezone);
    }

    public void update(String name, Gender gender, short age, short heightCm,
                       TrainingGoal trainingGoal, FitnessLevel fitnessLevel, String timezone) {
        this.name = name;
        this.gender = gender;
        this.age = age;
        this.heightCm = heightCm;
        this.trainingGoal = trainingGoal;
        this.fitnessLevel = fitnessLevel;
        this.timezone = timezone == null ? "UTC" : timezone;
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

    public Long getUserId() { return userId; }
    public String getName() { return name; }
    public Gender getGender() { return gender; }
    public short getAge() { return age; }
    public short getHeightCm() { return heightCm; }
    public TrainingGoal getTrainingGoal() { return trainingGoal; }
    public FitnessLevel getFitnessLevel() { return fitnessLevel; }
    public String getTimezone() { return timezone; }
}
