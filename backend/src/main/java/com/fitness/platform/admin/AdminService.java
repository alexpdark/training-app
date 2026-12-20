package com.fitness.platform.admin;

import com.fitness.platform.program.AccessType;
import com.fitness.platform.program.Difficulty;
import com.fitness.platform.program.Exercise;
import com.fitness.platform.program.ExerciseRepository;
import com.fitness.platform.program.ProgramExercise;
import com.fitness.platform.program.ProgramExerciseRepository;
import com.fitness.platform.program.ProgramService;
import com.fitness.platform.program.ProgramWorkout;
import com.fitness.platform.program.ProgramWorkoutRepository;
import com.fitness.platform.program.WorkoutProgram;
import com.fitness.platform.program.WorkoutProgramRepository;
import com.fitness.platform.user.User;
import com.fitness.platform.user.UserRepository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;

@Service
public class AdminService {
    private final UserRepository userRepository;
    private final WorkoutProgramRepository programRepository;
    private final ProgramWorkoutRepository workoutRepository;
    private final ProgramExerciseRepository programExerciseRepository;
    private final ExerciseRepository exerciseRepository;

    public AdminService(UserRepository userRepository,
                        WorkoutProgramRepository programRepository,
                        ProgramWorkoutRepository workoutRepository,
                        ProgramExerciseRepository programExerciseRepository,
                        ExerciseRepository exerciseRepository) {
        this.userRepository = userRepository;
        this.programRepository = programRepository;
        this.workoutRepository = workoutRepository;
        this.programExerciseRepository = programExerciseRepository;
        this.exerciseRepository = exerciseRepository;
    }

    @Transactional(readOnly = true)
    public Page<UserSummary> getUsers(int page, int size) {
        return userRepository.findAll(PageRequest.of(page, size, Sort.by("id").descending()))
                .map(user -> new UserSummary(
                        user.getId(), user.getTelegramUserId(),
                        user.getProfile() == null ? null : user.getProfile().getName(),
                        user.getRole(), user.getCreatedAt()
                ));
    }

    @Transactional(readOnly = true)
    public Page<ProgramService.ProgramSummary> getPrograms(int page, int size) {
        return programRepository.findAll(PageRequest.of(page, size, Sort.by("id").ascending()))
                .map(program -> new ProgramService.ProgramSummary(
                        program.getId(), program.getTitle(), program.getDescription(), program.getCoverUrl(),
                        program.getDifficulty(), program.getDurationWeeks(), program.getAccessType(),
                        program.getPriceStars(), workoutRepository.countByProgramId(program.getId())
                ));
    }

    @Transactional
    public ProgramService.ProgramSummary createProgram(ProgramRequest request) {
        validatePrice(request.accessType(), request.priceStars());
        WorkoutProgram program = new WorkoutProgram(
                request.title().trim(), request.description().trim(), request.coverUrl(),
                request.difficulty(), request.durationWeeks().shortValue(), request.accessType(),
                request.priceStars(), request.published()
        );
        return toProgramSummary(programRepository.save(program));
    }

    @Transactional
    public ProgramService.ProgramSummary updateProgram(long programId, ProgramRequest request) {
        WorkoutProgram program = findProgram(programId);
        validatePrice(request.accessType(), request.priceStars());
        program.update(request.title().trim(), request.description().trim(), request.coverUrl(),
                request.difficulty(), request.durationWeeks().shortValue(), request.accessType(),
                request.priceStars(), request.published());
        return toProgramSummary(program);
    }

    @Transactional
    public void archiveProgram(long programId) {
        findProgram(programId).archive();
    }

    @Transactional(readOnly = true)
    public ProgramAdminDetails getProgram(long programId) {
        WorkoutProgram program = findProgram(programId);
        List<ProgramWorkoutAdminDetails> workouts = workoutRepository
                .findAllByProgram_IdOrderBySequenceNo(programId).stream()
                .map(workout -> new ProgramWorkoutAdminDetails(
                        workout.getId(), workout.getTitle(), workout.getSequenceNo(),
                        programExerciseRepository.findAllByProgramWorkout_IdOrderBySequenceNo(workout.getId())
                                .stream().map(this::exerciseAssignment).toList()
                ))
                .toList();
        return new ProgramAdminDetails(toProgramSummary(program), program.isPublished(), workouts);
    }

    @Transactional
    public ProgramWorkoutAdminDetails createProgramWorkout(long programId, ProgramWorkoutRequest request) {
        WorkoutProgram program = findProgram(programId);
        short sequence = nextSequence(workoutRepository.findMaxSequenceNoByProgramId(programId));
        ProgramWorkout workout = workoutRepository.save(new ProgramWorkout(program, request.title().trim(), sequence));
        return new ProgramWorkoutAdminDetails(workout.getId(), workout.getTitle(), workout.getSequenceNo(), List.of());
    }

    @Transactional
    public ExerciseSummary createExercise(ExerciseRequest request) {
        return toExerciseSummary(exerciseRepository.save(
                new Exercise(request.name().trim(), request.technique().trim(), request.mediaUrl())
        ));
    }

    @Transactional
    public ExerciseSummary updateExercise(long exerciseId, ExerciseRequest request) {
        Exercise exercise = findExercise(exerciseId);
        exercise.update(request.name().trim(), request.technique().trim(), request.mediaUrl());
        return toExerciseSummary(exercise);
    }

    @Transactional
    public void archiveExercise(long exerciseId) {
        findExercise(exerciseId).archive();
    }

    @Transactional(readOnly = true)
    public Page<ExerciseSummary> getExercises(int page, int size) {
        return exerciseRepository.findAllByActiveTrueOrderById(PageRequest.of(page, size))
                .map(this::toExerciseSummary);
    }

    @Transactional
    public ProgramExerciseAdminDetails assignExercise(long workoutId, ExerciseAssignmentRequest request) {
        ProgramWorkout workout = workoutRepository.findById(workoutId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Program workout not found"));
        Exercise exercise = findExercise(request.exerciseId());
        if (!exercise.isActive()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Archived exercises cannot be assigned");
        }
        short sequence = nextSequence(programExerciseRepository.findMaxSequenceNoByProgramWorkoutId(workoutId));
        ProgramExercise assignment = programExerciseRepository.save(new ProgramExercise(
                workout, exercise, sequence, request.sets().shortValue(), request.reps().trim(),
                request.restSeconds(), request.recommendedWeightKg()
        ));
        return exerciseAssignment(assignment);
    }

    @Transactional
    public ProgramExerciseAdminDetails updateAssignment(long assignmentId, ExerciseAssignmentUpdateRequest request) {
        ProgramExercise assignment = programExerciseRepository.findById(assignmentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Program exercise not found"));
        assignment.update(request.sets().shortValue(), request.reps().trim(),
                request.restSeconds(), request.recommendedWeightKg());
        return exerciseAssignment(assignment);
    }

    @Transactional
    public void deleteAssignment(long assignmentId) {
        ProgramExercise assignment = programExerciseRepository.findById(assignmentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Program exercise not found"));
        programExerciseRepository.delete(assignment);
    }

    @Transactional
    public void deleteProgramWorkout(long workoutId) {
        ProgramWorkout workout = workoutRepository.findById(workoutId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Program workout not found"));
        workoutRepository.delete(workout);
    }

    private WorkoutProgram findProgram(long id) {
        return programRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Program not found"));
    }

    private Exercise findExercise(long id) {
        return exerciseRepository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Exercise not found"));
    }

    private short nextSequence(Short currentMaximum) {
        int next = (currentMaximum == null ? 0 : currentMaximum) + 1;
        if (next > Short.MAX_VALUE) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "The sequence limit has been reached");
        }
        return (short) next;
    }

    private void validatePrice(AccessType accessType, int priceStars) {
        if ((accessType == AccessType.FREE && priceStars != 0)
                || (accessType == AccessType.PAID && priceStars <= 0)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Free programs cost 0 Stars; paid programs require a positive price");
        }
    }

    private ProgramService.ProgramSummary toProgramSummary(WorkoutProgram program) {
        return new ProgramService.ProgramSummary(
                program.getId() == null ? 0 : program.getId(), program.getTitle(), program.getDescription(),
                program.getCoverUrl(), program.getDifficulty(), program.getDurationWeeks(), program.getAccessType(),
                program.getPriceStars(), program.getId() == null ? 0 : workoutRepository.countByProgramId(program.getId())
        );
    }

    private ExerciseSummary toExerciseSummary(Exercise exercise) {
        return new ExerciseSummary(exercise.getId(), exercise.getName(), exercise.getTechnique(),
                exercise.getMediaUrl(), exercise.isActive());
    }

    private ProgramExerciseAdminDetails exerciseAssignment(ProgramExercise assignment) {
        Exercise exercise = assignment.getExercise();
        return new ProgramExerciseAdminDetails(
                assignment.getId(), exercise.getId(), exercise.getName(), assignment.getSequenceNo(),
                assignment.getSets(), assignment.getReps(), assignment.getRestSeconds(),
                assignment.getRecommendedWeightKg()
        );
    }

    public record UserSummary(long id, long telegramUserId, String name,
                              com.fitness.platform.user.UserRole role, java.time.Instant createdAt) {
    }

    public record ProgramRequest(
            String title, String description, String coverUrl, Difficulty difficulty,
            Integer durationWeeks, AccessType accessType, Integer priceStars, boolean published
    ) {
    }

    public record ExerciseRequest(String name, String technique, String mediaUrl) {
    }

    public record ProgramWorkoutRequest(String title) {
    }

    public record ExerciseAssignmentRequest(
            long exerciseId, Integer sets, String reps, Integer restSeconds, BigDecimal recommendedWeightKg
    ) {
    }

    public record ExerciseAssignmentUpdateRequest(
            Integer sets, String reps, Integer restSeconds, BigDecimal recommendedWeightKg
    ) {
    }

    public record ProgramAdminDetails(
            ProgramService.ProgramSummary program, boolean published, List<ProgramWorkoutAdminDetails> workouts
    ) {
    }

    public record ProgramWorkoutAdminDetails(
            long id, String title, short sequenceNo, List<ProgramExerciseAdminDetails> exercises
    ) {
    }

    public record ProgramExerciseAdminDetails(
            long id, long exerciseId, String name, short sequenceNo, short sets, String reps,
            int restSeconds, BigDecimal recommendedWeightKg
    ) {
    }

    public record ExerciseSummary(long id, String name, String technique, String mediaUrl, boolean active) {
    }
}
