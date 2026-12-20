package com.fitness.platform.workout;

import com.fitness.platform.program.AccessType;
import com.fitness.platform.program.ProgramExercise;
import com.fitness.platform.program.ProgramPurchaseRepository;
import com.fitness.platform.program.ProgramWorkout;
import com.fitness.platform.program.ProgramWorkoutRepository;
import com.fitness.platform.user.User;
import com.fitness.platform.user.UserRepository;
import com.fitness.platform.user.UserProfileRepository;
import com.fitness.platform.user.UserProfile;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.ZoneId;
import java.time.Clock;
import java.time.Instant;
import java.time.DateTimeException;
import java.util.List;

@Service
public class WorkoutService {
    private final WorkoutRepository workoutRepository;
    private final ProgramWorkoutRepository programWorkoutRepository;
    private final ProgramPurchaseRepository purchaseRepository;
    private final UserRepository userRepository;
    private final UserProfileRepository profileRepository;
    private final Clock clock;

    public WorkoutService(WorkoutRepository workoutRepository,
                          ProgramWorkoutRepository programWorkoutRepository,
                          ProgramPurchaseRepository purchaseRepository,
                          UserRepository userRepository,
                          UserProfileRepository profileRepository,
                          Clock clock) {
        this.workoutRepository = workoutRepository;
        this.programWorkoutRepository = programWorkoutRepository;
        this.purchaseRepository = purchaseRepository;
        this.userRepository = userRepository;
        this.profileRepository = profileRepository;
        this.clock = clock;
    }

    @Transactional
    public WorkoutResponse startWorkout(long userId, long programWorkoutId) {
        return startWorkout(userId, new StartWorkoutRequest(programWorkoutId, null, null));
    }

    @Transactional
    public WorkoutResponse startWorkout(long userId, StartWorkoutRequest request) {
        if (request.programWorkoutId() == null) {
            return startCustomWorkout(userId, request);
        }
        if (request.title() != null || request.exercises() != null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Choose either a program workout or custom workout details");
        }
        return startProgramWorkout(userId, request.programWorkoutId());
    }

    private WorkoutResponse startCustomWorkout(long userId, StartWorkoutRequest request) {
        if (request.title() == null || request.title().isBlank()
                || request.exercises() == null || request.exercises().isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "A title and at least one exercise are required for a custom workout");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        Workout workout = new Workout(user, request.title().trim());
        short sequenceNo = 1;
        for (CustomExerciseRequest exercise : request.exercises()) {
            workout.addExercise(new WorkoutExercise(
                    workout, sequenceNo++, exercise.name().trim(), exercise.technique().trim(),
                    exercise.mediaUrl(), exercise.sets().shortValue(), exercise.reps().trim(),
                    exercise.restSeconds(), exercise.recommendedWeightKg()
            ));
        }
        return toResponse(workoutRepository.saveAndFlush(workout));
    }

    private WorkoutResponse startProgramWorkout(long userId, long programWorkoutId) {
        ProgramWorkout template = programWorkoutRepository.findByIdWithExercises(programWorkoutId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Workout template not found"));
        if (!template.getProgram().isPublished()) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Workout template not found");
        }
        if (template.getProgram().getAccessType() == AccessType.PAID
                && !purchaseRepository.existsByUser_IdAndProgram_IdAndRevokedAtIsNull(
                        userId, template.getProgram().getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Purchase required to access this program");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));

        Workout workout = new Workout(user, template);
        for (ProgramExercise exercise : template.getExercises()) {
            workout.addExercise(new WorkoutExercise(workout, exercise));
        }
        return toResponse(workoutRepository.save(workout));
    }

    @Transactional(readOnly = true)
    public WorkoutResponse getWorkout(long userId, long workoutId) {
        return toResponse(findWorkout(userId, workoutId));
    }

    @Transactional(readOnly = true)
    public java.util.Optional<WorkoutResponse> getActiveWorkout(long userId) {
        return workoutRepository.findFirstByUser_IdAndCompletedAtIsNullOrderByStartedAtDesc(userId)
                .map(this::toResponse);
    }

    @Transactional(readOnly = true)
    public List<WorkoutResponse> getWorkoutHistory(long userId, LocalDate from, LocalDate to) {
        if ((from == null) != (to == null)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Both from and to dates are required");
        }
        if (from != null && to.isBefore(from)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The to date must not be before the from date");
        }
        List<Workout> workouts;
        if (from == null) {
            workouts = workoutRepository.findAllByUser_IdAndCompletedAtIsNotNullOrderByCompletedAtDesc(userId);
        } else {
            ZoneId timezone = timezoneForUser(userId);
            Instant start = from.atStartOfDay(timezone).toInstant();
            Instant end;
            try {
                end = to.plusDays(1).atStartOfDay(timezone).toInstant();
            } catch (DateTimeException exception) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The to date is outside the supported range");
            }
            workouts = workoutRepository
                    .findAllByUser_IdAndCompletedAtIsNotNullAndCompletedAtGreaterThanEqualAndCompletedAtLessThanOrderByCompletedAtDesc(
                            userId, start, end
                    );
        }
        return workouts.stream().map(this::toResponse).toList();
    }

    @Transactional
    public WorkoutResponse addNote(long userId, long workoutId, String content) {
        Workout workout = findWorkout(userId, workoutId);
        workout.addNote(new UserNote(workout, content.trim()));
        workoutRepository.saveAndFlush(workout);
        return toResponse(workout);
    }

    @Transactional(readOnly = true)
    public WorkoutSummary getSummary(long userId) {
        ZoneId timezone = timezoneForUser(userId);
        LocalDate today = LocalDate.now(clock.withZone(timezone));
        LocalDate weekStart = today.with(java.time.DayOfWeek.MONDAY);
        Instant weekFrom = weekStart.atStartOfDay(timezone).toInstant();
        Instant weekTo = weekStart.plusWeeks(1).atStartOfDay(timezone).toInstant();
        LocalDate monthStart = today.withDayOfMonth(1);
        Instant monthFrom = monthStart.atStartOfDay(timezone).toInstant();
        Instant monthTo = monthStart.plusMonths(1).atStartOfDay(timezone).toInstant();
        return new WorkoutSummary(
                workoutRepository.countByUser_IdAndCompletedAtGreaterThanEqualAndCompletedAtLessThan(
                        userId, weekFrom, weekTo
                ),
                workoutRepository.countByUser_IdAndCompletedAtGreaterThanEqualAndCompletedAtLessThan(
                        userId, monthFrom, monthTo
                )
        );
    }

    private ZoneId timezoneForUser(long userId) {
        return profileRepository.findById(userId).map(UserProfile::getTimezone)
                .map(ZoneId::of).orElse(ZoneOffset.UTC);
    }

    @Transactional(readOnly = true)
    public List<PersonalRecord> getPersonalRecords(long userId) {
        return workoutRepository.findPersonalRecords(userId).stream()
                .map(record -> new PersonalRecord(
                        record.getExerciseName(), record.getMaxWeightKg(),
                        record.getMaxReps() == null ? null : record.getMaxReps().intValue()
                ))
                .toList();
    }

    @Transactional
    public WorkoutResponse markExerciseSkipped(long userId, long workoutId, long exerciseId, boolean skipped) {
        Workout workout = findWorkout(userId, workoutId);
        ensureActive(workout);
        WorkoutExercise exercise = findExercise(workout, exerciseId);
        exercise.markSkipped(skipped);
        return toResponse(workout);
    }

    @Transactional
    public WorkoutResponse addCustomExercise(long userId, long workoutId, CustomExerciseRequest request) {
        Workout workout = findWorkout(userId, workoutId);
        ensureActive(workout);
        if (workout.getSource() != WorkoutSource.CUSTOM) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Exercises can only be added to custom workouts");
        }
        if (workout.getExercises().size() >= 50) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A custom workout cannot contain more than 50 exercises");
        }
        short sequenceNo = (short) (workout.getExercises().stream()
                .mapToInt(WorkoutExercise::getSequenceNo)
                .max()
                .orElse(0) + 1);
        workout.addExercise(new WorkoutExercise(
                workout, sequenceNo, request.name().trim(), request.technique().trim(), request.mediaUrl(),
                request.sets().shortValue(), request.reps().trim(), request.restSeconds(),
                request.recommendedWeightKg()
        ));
        workoutRepository.saveAndFlush(workout);
        return toResponse(workout);
    }

    @Transactional
    public WorkoutResponse recordSet(long userId, long workoutId, long exerciseId, WorkoutSetRequest request) {
        Workout workout = findWorkout(userId, workoutId);
        ensureActive(workout);
        WorkoutExercise exercise = findExercise(workout, exerciseId);
        if (exercise.isSkipped()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Cannot record a set for a skipped exercise");
        }
        if (exercise.getSets().stream().anyMatch(set -> set.getSetNo() == request.setNo())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Set number already exists");
        }
        validateCompletedSet(request.actualReps(), request.completed());
        WorkoutSet set = new WorkoutSet(exercise, request.setNo().shortValue());
        set.update(request.actualWeightKg(), request.actualReps(), request.completed());
        exercise.addSet(set);
        workoutRepository.saveAndFlush(workout);
        return toResponse(workout);
    }

    @Transactional
    public WorkoutResponse updateSet(long userId, long workoutId, long setId, WorkoutSetUpdateRequest request) {
        Workout workout = findWorkout(userId, workoutId);
        ensureActive(workout);
        WorkoutSet set = workout.getExercises().stream()
                .flatMap(exercise -> exercise.getSets().stream())
                .filter(candidate -> candidate.getId().equals(setId))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Workout set not found"));
        validateCompletedSet(request.actualReps(), request.completed());
        set.update(request.actualWeightKg(), request.actualReps(), request.completed());
        return toResponse(workout);
    }

    @Transactional
    public WorkoutResponse completeWorkout(long userId, long workoutId) {
        Workout workout = findWorkout(userId, workoutId);
        workout.complete(Instant.now());
        return toResponse(workout);
    }

    private Workout findWorkout(long userId, long workoutId) {
        return workoutRepository.findByIdAndUser_Id(workoutId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Workout not found"));
    }

    private WorkoutExercise findExercise(Workout workout, long exerciseId) {
        return workout.getExercises().stream()
                .filter(exercise -> exercise.getId().equals(exerciseId))
                .findFirst()
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Workout exercise not found"));
    }

    private void ensureActive(Workout workout) {
        if (workout.getCompletedAt() != null) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Workout is already completed");
        }
    }

    private void validateCompletedSet(Short actualReps, boolean completed) {
        if (completed && (actualReps == null || actualReps < 1)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Completed sets require at least one repetition");
        }
    }

    private WorkoutResponse toResponse(Workout workout) {
        ProgramWorkout template = workout.getProgramWorkout();
        return new WorkoutResponse(
                workout.getId(),
                template == null ? null : template.getId(),
                workout.getTitleSnapshot(),
                workout.getSource(),
                workout.getStartedAt(),
                workout.getCompletedAt(),
                workout.getDurationSeconds(),
                workout.getExercises().stream().map(this::exerciseResponse).toList(),
                workout.getNotes().stream().map(note -> new WorkoutNoteResponse(
                        note.getId(), note.getContent(), note.getCreatedAt()
                )).toList()
        );
    }

    private WorkoutExerciseResponse exerciseResponse(WorkoutExercise exercise) {
        return new WorkoutExerciseResponse(
                exercise.getId(),
                exercise.getSequenceNo(),
                exercise.getNameSnapshot(),
                exercise.getTechniqueSnapshot(),
                exercise.getMediaUrlSnapshot(),
                exercise.isSkipped(),
                exercise.getPrescribedSets(),
                exercise.getPrescribedReps(),
                exercise.getRecommendedWeightKg(),
                exercise.getRestSeconds(),
                exercise.getSets().stream().map(this::setResponse).toList()
        );
    }

    private WorkoutSetResponse setResponse(WorkoutSet set) {
        return new WorkoutSetResponse(set.getId(), set.getSetNo(), set.getActualWeightKg(),
                set.getActualReps(), set.isCompleted());
    }

    public record WorkoutResponse(
            long id,
            Long programWorkoutId,
            String title,
            WorkoutSource source,
            Instant startedAt,
            Instant completedAt,
            Integer durationSeconds,
            List<WorkoutExerciseResponse> exercises,
            List<WorkoutNoteResponse> notes
    ) {
    }

    public record WorkoutExerciseResponse(
            long id,
            short sequenceNo,
            String name,
            String technique,
            String mediaUrl,
            boolean skipped,
            short prescribedSets,
            String prescribedReps,
            BigDecimal recommendedWeightKg,
            int restSeconds,
            List<WorkoutSetResponse> sets
    ) {
    }

    public record WorkoutSetResponse(
            long id,
            short setNo,
            BigDecimal actualWeightKg,
            Short actualReps,
            boolean completed
    ) {
    }

    public record WorkoutNoteResponse(long id, String content, Instant createdAt) {
    }

    public record WorkoutSummary(long workoutsThisWeek, long workoutsThisMonth) {
    }

    public record PersonalRecord(String exerciseName, BigDecimal maxWeightKg, Integer maxReps) {
    }
}
