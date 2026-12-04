package com.fitness.platform.workout;

import com.fitness.platform.program.Exercise;
import com.fitness.platform.program.ProgramExercise;
import jakarta.persistence.CascadeType;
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

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "workout_exercises")
public class WorkoutExercise {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false, fetch = FetchType.LAZY)
    @JoinColumn(name = "workout_id", nullable = false)
    private Workout workout;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "exercise_id")
    private Exercise exercise;

    @Column(name = "name_snapshot", nullable = false, length = 180)
    private String nameSnapshot;

    @Column(name = "technique_snapshot", nullable = false, columnDefinition = "text")
    private String techniqueSnapshot;

    @Column(name = "media_url_snapshot", length = 2048)
    private String mediaUrlSnapshot;

    @Column(nullable = false)
    private boolean skipped;

    @Column(name = "sequence_no", nullable = false)
    private short sequenceNo;

    @Column(name = "prescribed_sets", nullable = false)
    private short prescribedSets;

    @Column(name = "prescribed_reps", nullable = false, length = 40)
    private String prescribedReps;

    @Column(name = "recommended_weight_kg", precision = 6, scale = 2)
    private BigDecimal recommendedWeightKg;

    @Column(name = "rest_seconds", nullable = false)
    private int restSeconds;

    @OneToMany(mappedBy = "workoutExercise", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("setNo")
    private List<WorkoutSet> sets = new ArrayList<>();

    protected WorkoutExercise() {
    }

    public WorkoutExercise(Workout workout, ProgramExercise template) {
        this.workout = workout;
        Exercise templateExercise = template.getExercise();
        this.exercise = templateExercise;
        this.nameSnapshot = templateExercise.getName();
        this.techniqueSnapshot = templateExercise.getTechnique();
        this.mediaUrlSnapshot = templateExercise.getMediaUrl();
        this.sequenceNo = template.getSequenceNo();
        this.prescribedSets = template.getSets();
        this.prescribedReps = template.getReps();
        this.recommendedWeightKg = template.getRecommendedWeightKg();
        this.restSeconds = template.getRestSeconds();
        for (int setNo = 1; setNo <= prescribedSets; setNo++) {
            sets.add(new WorkoutSet(this, (short) setNo));
        }
    }

    public WorkoutExercise(Workout workout, short sequenceNo, String name, String technique, String mediaUrl,
                           short sets, String reps, int restSeconds, BigDecimal recommendedWeightKg) {
        this.workout = workout;
        this.nameSnapshot = name;
        this.techniqueSnapshot = technique;
        this.mediaUrlSnapshot = mediaUrl;
        this.sequenceNo = sequenceNo;
        this.prescribedSets = sets;
        this.prescribedReps = reps;
        this.restSeconds = restSeconds;
        this.recommendedWeightKg = recommendedWeightKg;
        for (int setNo = 1; setNo <= sets; setNo++) {
            this.sets.add(new WorkoutSet(this, (short) setNo));
        }
    }

    public void addSet(WorkoutSet set) {
        sets.add(set);
    }

    public void markSkipped(boolean skipped) {
        this.skipped = skipped;
    }

    public Long getId() { return id; }
    public String getNameSnapshot() { return nameSnapshot; }
    public String getTechniqueSnapshot() { return techniqueSnapshot; }
    public String getMediaUrlSnapshot() { return mediaUrlSnapshot; }
    public boolean isSkipped() { return skipped; }
    public short getSequenceNo() { return sequenceNo; }
    public short getPrescribedSets() { return prescribedSets; }
    public String getPrescribedReps() { return prescribedReps; }
    public BigDecimal getRecommendedWeightKg() { return recommendedWeightKg; }
    public int getRestSeconds() { return restSeconds; }
    public List<WorkoutSet> getSets() { return sets; }
}
