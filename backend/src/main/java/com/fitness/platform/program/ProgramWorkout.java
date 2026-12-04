package com.fitness.platform.program;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "program_workouts")
public class ProgramWorkout {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "program_id", nullable = false)
    private WorkoutProgram program;

    @Column(nullable = false, length = 180)
    private String title;

    @Column(name = "sequence_no", nullable = false)
    private short sequenceNo;

    @OneToMany(mappedBy = "programWorkout", fetch = FetchType.LAZY)
    @OrderBy("sequenceNo")
    private List<ProgramExercise> exercises = new ArrayList<>();

    protected ProgramWorkout() {
    }

    public ProgramWorkout(WorkoutProgram program, String title, short sequenceNo) {
        this.program = program;
        this.title = title;
        this.sequenceNo = sequenceNo;
    }

    public Long getId() { return id; }
    public WorkoutProgram getProgram() { return program; }
    public String getTitle() { return title; }
    public short getSequenceNo() { return sequenceNo; }
    public List<ProgramExercise> getExercises() { return exercises; }
}
