package com.fitness.platform.program;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;

@Entity
@Table(name = "program_exercises")
public class ProgramExercise {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "program_workout_id", nullable = false)
    private ProgramWorkout programWorkout;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "exercise_id", nullable = false)
    private Exercise exercise;

    @Column(name = "sequence_no", nullable = false)
    private short sequenceNo;

    @Column(nullable = false)
    private short sets;

    @Column(nullable = false, length = 40)
    private String reps;

    @Column(name = "rest_seconds", nullable = false)
    private int restSeconds;

    @Column(name = "recommended_weight_kg", precision = 6, scale = 2)
    private BigDecimal recommendedWeightKg;

    protected ProgramExercise() {
    }

    public ProgramExercise(ProgramWorkout programWorkout, Exercise exercise, short sequenceNo,
                          short sets, String reps, int restSeconds, BigDecimal recommendedWeightKg) {
        this.programWorkout = programWorkout;
        this.exercise = exercise;
        this.sequenceNo = sequenceNo;
        this.sets = sets;
        this.reps = reps;
        this.restSeconds = restSeconds;
        this.recommendedWeightKg = recommendedWeightKg;
    }

    public void update(short sets, String reps, int restSeconds, BigDecimal recommendedWeightKg) {
        this.sets = sets;
        this.reps = reps;
        this.restSeconds = restSeconds;
        this.recommendedWeightKg = recommendedWeightKg;
    }

    public Long getId() { return id; }
    public short getSequenceNo() { return sequenceNo; }
    public short getSets() { return sets; }
    public String getReps() { return reps; }
    public int getRestSeconds() { return restSeconds; }
    public BigDecimal getRecommendedWeightKg() { return recommendedWeightKg; }
    public Exercise getExercise() { return exercise; }
}
