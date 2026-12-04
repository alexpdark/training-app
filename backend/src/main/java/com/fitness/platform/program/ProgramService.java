package com.fitness.platform.program;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class ProgramService {
    private final WorkoutProgramRepository programRepository;
    private final ProgramWorkoutRepository workoutRepository;
    private final ProgramPurchaseRepository purchaseRepository;

    public ProgramService(WorkoutProgramRepository programRepository,
                          ProgramWorkoutRepository workoutRepository,
                          ProgramPurchaseRepository purchaseRepository) {
        this.programRepository = programRepository;
        this.workoutRepository = workoutRepository;
        this.purchaseRepository = purchaseRepository;
    }

    @Transactional(readOnly = true)
    public List<ProgramSummary> getPrograms(AccessType accessType) {
        List<WorkoutProgram> programs = accessType == null
                ? programRepository.findAllByPublishedTrueOrderById()
                : programRepository.findAllByPublishedTrueAndAccessTypeOrderById(accessType);
        return programs.stream().map(this::summary).toList();
    }

    @Transactional(readOnly = true)
    public ProgramDetails getProgram(long programId) {
        WorkoutProgram program = findPublishedProgram(programId);
        return new ProgramDetails(
                program.getId(),
                program.getTitle(),
                program.getDescription(),
                program.getCoverUrl(),
                program.getDifficulty(),
                program.getDurationWeeks(),
                program.getAccessType(),
                program.getPriceStars(),
                workoutRepository.countByProgramId(programId)
        );
    }

    @Transactional(readOnly = true)
    public List<ProgramWorkoutDetails> getProgramWorkouts(long userId, long programId) {
        WorkoutProgram program = findPublishedProgram(programId);
        if (program.getAccessType() == AccessType.PAID
                && !purchaseRepository.existsByUser_IdAndProgram_IdAndRevokedAtIsNull(userId, programId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Purchase required to access this program");
        }
        return workoutRepository.findProgramWorkoutsWithExercises(programId).stream()
                .map(ProgramWorkoutDetails::from)
                .toList();
    }

    private WorkoutProgram findPublishedProgram(long id) {
        return programRepository.findByIdAndPublishedTrue(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Program not found"));
    }

    private ProgramSummary summary(WorkoutProgram program) {
        return new ProgramSummary(
                program.getId(),
                program.getTitle(),
                program.getDescription(),
                program.getCoverUrl(),
                program.getDifficulty(),
                program.getDurationWeeks(),
                program.getAccessType(),
                program.getPriceStars(),
                workoutRepository.countByProgramId(program.getId())
        );
    }

    public record ProgramSummary(
            long id, String title, String description, String coverUrl, Difficulty difficulty,
            short durationWeeks, AccessType accessType, int priceStars, long workoutCount
    ) {
    }

    public record ProgramDetails(
            long id, String title, String description, String coverUrl, Difficulty difficulty,
            short durationWeeks, AccessType accessType, int priceStars, long workoutCount
    ) {
    }

    public record ProgramWorkoutDetails(long id, String title, short sequenceNo, List<ProgramExerciseDetails> exercises) {
        static ProgramWorkoutDetails from(ProgramWorkout workout) {
            return new ProgramWorkoutDetails(workout.getId(), workout.getTitle(), workout.getSequenceNo(),
                    workout.getExercises().stream().map(ProgramExerciseDetails::from).toList());
        }
    }

    public record ProgramExerciseDetails(
            long id, short sequenceNo, String name, String technique, String mediaUrl,
            short sets, String reps, int restSeconds, java.math.BigDecimal recommendedWeightKg
    ) {
        static ProgramExerciseDetails from(ProgramExercise programExercise) {
            Exercise exercise = programExercise.getExercise();
            return new ProgramExerciseDetails(
                    exercise.getId(), programExercise.getSequenceNo(), exercise.getName(), exercise.getTechnique(),
                    exercise.getMediaUrl(), programExercise.getSets(), programExercise.getReps(),
                    programExercise.getRestSeconds(), programExercise.getRecommendedWeightKg()
            );
        }
    }
}
