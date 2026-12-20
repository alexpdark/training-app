package com.fitness.platform.workout;

import com.fitness.platform.program.ProgramWorkout;
import com.fitness.platform.program.WorkoutProgram;
import com.fitness.platform.user.User;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "workouts")
public class Workout {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "program_workout_id")
    private ProgramWorkout programWorkout;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "program_id")
    private WorkoutProgram program;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.NAMED_ENUM)
    @Column(nullable = false, columnDefinition = "workout_source")
    private WorkoutSource source;

    @Column(name = "started_at", nullable = false)
    private Instant startedAt;

    @Column(name = "completed_at")
    private Instant completedAt;

    @Column(name = "duration_seconds")
    private Integer durationSeconds;

    @Column(name = "title_snapshot", nullable = false, length = 180)
    private String titleSnapshot;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @OneToMany(mappedBy = "workout", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("sequenceNo")
    private List<WorkoutExercise> exercises = new ArrayList<>();

    @OneToMany(mappedBy = "workout", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("createdAt")
    private List<UserNote> notes = new ArrayList<>();

    protected Workout() {
    }

    public Workout(User user, ProgramWorkout programWorkout) {
        this.user = user;
        this.programWorkout = programWorkout;
        this.program = programWorkout.getProgram();
        this.source = WorkoutSource.PROGRAM;
        this.titleSnapshot = programWorkout.getTitle();
        this.startedAt = Instant.now();
    }

    public Workout(User user, String title) {
        this.user = user;
        this.source = WorkoutSource.CUSTOM;
        this.titleSnapshot = title;
        this.startedAt = Instant.now();
    }

    public void addExercise(WorkoutExercise exercise) {
        exercises.add(exercise);
    }

    public void addNote(UserNote note) {
        notes.add(note);
    }

    public void complete(Instant completedAt) {
        if (this.completedAt == null) {
            this.completedAt = completedAt;
            this.durationSeconds = (int) Math.min(
                    Duration.between(startedAt, completedAt).toSeconds(), Integer.MAX_VALUE
            );
        }
    }

    @PrePersist
    void onCreate() {
        if (startedAt == null) startedAt = Instant.now();
        createdAt = Instant.now();
    }

    public Long getId() { return id; }
    public ProgramWorkout getProgramWorkout() { return programWorkout; }
    public WorkoutProgram getProgram() { return program; }
    public String getTitleSnapshot() { return titleSnapshot; }
    public WorkoutSource getSource() { return source; }
    public Instant getStartedAt() { return startedAt; }
    public Instant getCompletedAt() { return completedAt; }
    public Integer getDurationSeconds() { return durationSeconds; }
    public List<WorkoutExercise> getExercises() { return exercises; }
    public List<UserNote> getNotes() { return notes; }
}
