package com.fitness.platform.program;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ProgramExerciseRepository extends JpaRepository<ProgramExercise, Long> {
    java.util.List<ProgramExercise> findAllByProgramWorkout_IdOrderBySequenceNo(long programWorkoutId);
    java.util.Optional<ProgramExercise> findByIdAndProgramWorkout_Id(long id, long programWorkoutId);

    @Query("select max(assignment.sequenceNo) from ProgramExercise assignment " +
            "where assignment.programWorkout.id = :programWorkoutId")
    Short findMaxSequenceNoByProgramWorkoutId(@Param("programWorkoutId") long programWorkoutId);
}
