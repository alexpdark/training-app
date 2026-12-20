package com.fitness.platform.workout;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface WorkoutRepository extends JpaRepository<Workout, Long> {
    Optional<Workout> findByIdAndUser_Id(long workoutId, long userId);
    Optional<Workout> findFirstByUser_IdAndCompletedAtIsNullOrderByStartedAtDesc(long userId);
    boolean existsByUser_IdAndCompletedAtIsNull(long userId);

    List<Workout> findAllByUser_IdAndCompletedAtIsNotNullOrderByCompletedAtDesc(long userId);

    List<Workout> findAllByUser_IdAndCompletedAtIsNotNullAndCompletedAtGreaterThanEqualAndCompletedAtLessThanOrderByCompletedAtDesc(
            long userId, Instant from, Instant to
    );

    long countByUser_IdAndCompletedAtGreaterThanEqualAndCompletedAtLessThan(long userId, Instant from, Instant to);

    @Query(value = """
            select count(*)
            from workouts w
            where w.user_id = :userId and w.program_id = :programId and w.completed_at is not null
            """, nativeQuery = true)
    long countCompletedByUserAndProgram(@Param("userId") long userId, @Param("programId") long programId);

    @Query(value = """
            select we.name_snapshot as "exerciseName",
                   max(ws.actual_weight_kg) as "maxWeightKg",
                   max(ws.actual_reps) as "maxReps"
            from workout_sets ws
            join workout_exercises we on we.id = ws.workout_exercise_id
            join workouts w on w.id = we.workout_id
            where w.user_id = :userId
              and w.completed_at is not null
              and ws.completed = true
            group by we.name_snapshot
            order by max(ws.actual_weight_kg) desc nulls last, max(ws.actual_reps) desc
            """, nativeQuery = true)
    List<PersonalRecordProjection> findPersonalRecords(long userId);

    interface PersonalRecordProjection {
        String getExerciseName();
        java.math.BigDecimal getMaxWeightKg();
        Short getMaxReps();
    }
}
