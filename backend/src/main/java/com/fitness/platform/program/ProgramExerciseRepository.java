package com.fitness.platform.program;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProgramExerciseRepository extends JpaRepository<ProgramExercise, Long> {
    java.util.List<ProgramExercise> findAllByProgramWorkout_IdOrderBySequenceNo(long programWorkoutId);
    java.util.Optional<ProgramExercise> findByIdAndProgramWorkout_Id(long id, long programWorkoutId);

    @Query(value = "select coalesce(max(sequence_no), 0)::integer from program_exercises where program_workout_id = :workoutId",
            nativeQuery = true)
    int findMaxSequenceNoByProgramWorkoutId(@Param("workoutId") long workoutId);
}
