package com.fitness.platform.program;

import org.springframework.data.jpa.repository.JpaRepository;

public interface ProgramExerciseRepository extends JpaRepository<ProgramExercise, Long> {
    java.util.List<ProgramExercise> findAllByProgramWorkout_IdOrderBySequenceNo(long programWorkoutId);
    java.util.Optional<ProgramExercise> findByIdAndProgramWorkout_Id(long id, long programWorkoutId);
}
