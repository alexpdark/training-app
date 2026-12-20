package com.fitness.platform.workout;

import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Pattern;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.format.annotation.DateTimeFormat;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/workouts")
@SecurityRequirement(name = "bearerAuth")
public class WorkoutController {
    private final WorkoutService workoutService;

    public WorkoutController(WorkoutService workoutService) {
        this.workoutService = workoutService;
    }

    @GetMapping
    public List<WorkoutService.WorkoutResponse> getWorkoutHistory(
            @AuthenticationPrincipal Jwt jwt,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to
    ) {
        return workoutService.getWorkoutHistory(userId(jwt), from, to);
    }

    @GetMapping("/active")
    public ResponseEntity<WorkoutService.WorkoutResponse> getActiveWorkout(@AuthenticationPrincipal Jwt jwt) {
        return workoutService.getActiveWorkout(userId(jwt))
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PostMapping
    public ResponseEntity<WorkoutService.WorkoutResponse> startWorkout(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody StartWorkoutRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(workoutService.startWorkout(userId(jwt), request));
    }

    @GetMapping("/{workoutId}")
    public WorkoutService.WorkoutResponse getWorkout(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable long workoutId
    ) {
        return workoutService.getWorkout(userId(jwt), workoutId);
    }

    @PatchMapping("/{workoutId}/exercises/{exerciseId}")
    public WorkoutService.WorkoutResponse markExerciseSkipped(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable long workoutId,
            @PathVariable long exerciseId,
            @Valid @RequestBody SkipExerciseRequest request
    ) {
        return workoutService.markExerciseSkipped(userId(jwt), workoutId, exerciseId, request.skipped());
    }

    @PostMapping("/{workoutId}/exercises")
    public WorkoutService.WorkoutResponse addCustomExercise(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable long workoutId,
            @Valid @RequestBody CustomExerciseRequest request
    ) {
        return workoutService.addCustomExercise(userId(jwt), workoutId, request);
    }

    @PostMapping("/{workoutId}/exercises/{exerciseId}/sets")
    public ResponseEntity<WorkoutService.WorkoutResponse> recordSet(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable long workoutId,
            @PathVariable long exerciseId,
            @Valid @RequestBody WorkoutSetRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(
                workoutService.recordSet(userId(jwt), workoutId, exerciseId, request));
    }

    @PatchMapping("/{workoutId}/sets/{setId}")
    public WorkoutService.WorkoutResponse updateSet(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable long workoutId,
            @PathVariable long setId,
            @Valid @RequestBody WorkoutSetUpdateRequest request
    ) {
        return workoutService.updateSet(userId(jwt), workoutId, setId, request);
    }

    @PostMapping("/{workoutId}/complete")
    public WorkoutService.WorkoutResponse completeWorkout(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable long workoutId
    ) {
        return workoutService.completeWorkout(userId(jwt), workoutId);
    }

    @PostMapping("/{workoutId}/notes")
    public WorkoutService.WorkoutResponse addNote(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable long workoutId,
            @Valid @RequestBody WorkoutNoteRequest request
    ) {
        return workoutService.addNote(userId(jwt), workoutId, request.content());
    }

    private long userId(Jwt jwt) {
        return Long.parseLong(jwt.getSubject());
    }
}

record StartWorkoutRequest(
        @Positive Long programWorkoutId,
        @Size(max = 180) String title,
        @Size(min = 1, max = 50) List<@Valid CustomExerciseRequest> exercises
) {
}

record CustomExerciseRequest(
        @NotBlank @Size(max = 180) String name,
        @NotBlank @Size(max = 5000) String technique,
        @Size(max = 2048) @Pattern(regexp = "https://\\S+") String mediaUrl,
        @NotNull @Min(1) @Max(30) Integer sets,
        @NotBlank @Size(max = 40) String reps,
        @Min(0) @Max(3600) int restSeconds,
        @DecimalMin("0.00") @DecimalMax("9999.99") BigDecimal recommendedWeightKg
) {
}

record SkipExerciseRequest(@NotNull Boolean skipped) {
}

record WorkoutSetRequest(
        @NotNull @Min(1) @Max(32767) Integer setNo,
        @DecimalMin("0.00") @DecimalMax("9999.99") BigDecimal actualWeightKg,
        @Min(0) @Max(32767) Short actualReps,
        @NotNull Boolean completed
) {
}

record WorkoutSetUpdateRequest(
        @DecimalMin("0.00") @DecimalMax("9999.99") BigDecimal actualWeightKg,
        @Min(0) @Max(32767) Short actualReps,
        @NotNull Boolean completed
) {
}

record WorkoutNoteRequest(@jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max = 4000) String content) {
}
