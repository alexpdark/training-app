package com.fitness.platform.workout;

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
@Table(name = "workout_sets")
public class WorkoutSet {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "workout_exercise_id", nullable = false)
    private WorkoutExercise workoutExercise;

    @Column(name = "set_no", nullable = false)
    private short setNo;

    @Column(name = "actual_weight_kg", precision = 6, scale = 2)
    private BigDecimal actualWeightKg;

    @Column(name = "actual_reps")
    private Short actualReps;

    @Column(nullable = false)
    private boolean completed;

    protected WorkoutSet() {
    }

    public WorkoutSet(WorkoutExercise workoutExercise, short setNo) {
        this.workoutExercise = workoutExercise;
        this.setNo = setNo;
    }

    public void update(BigDecimal actualWeightKg, Short actualReps, boolean completed) {
        this.actualWeightKg = actualWeightKg;
        this.actualReps = actualReps;
        this.completed = completed;
    }

    public Long getId() { return id; }
    public short getSetNo() { return setNo; }
    public BigDecimal getActualWeightKg() { return actualWeightKg; }
    public Short getActualReps() { return actualReps; }
    public boolean isCompleted() { return completed; }
}
