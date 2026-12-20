package com.fitness.platform.program;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ProgramWorkoutRepository extends JpaRepository<ProgramWorkout, Long> {
    @Query("""
            select distinct workout from ProgramWorkout workout
            join fetch workout.program program
            left join fetch workout.exercises programExercise
            left join fetch programExercise.exercise
            where workout.id = :workoutId
            """)
    Optional<ProgramWorkout> findByIdWithExercises(long workoutId);

    @Query("""
            select distinct workout from ProgramWorkout workout
            left join fetch workout.exercises programExercise
            left join fetch programExercise.exercise
            where workout.program.id = :programId
            order by workout.sequenceNo, programExercise.sequenceNo
            """)
    List<ProgramWorkout> findProgramWorkoutsWithExercises(long programId);

    long countByProgramId(long programId);
    java.util.List<ProgramWorkout> findAllByProgram_IdOrderBySequenceNo(long programId);
    java.util.Optional<ProgramWorkout> findByIdAndProgram_Id(long id, long programId);

    @Query(value = "select coalesce(max(sequence_no), 0)::integer from program_workouts where program_id = :programId",
            nativeQuery = true)
    int findMaxSequenceNoByProgramId(@Param("programId") long programId);
}
