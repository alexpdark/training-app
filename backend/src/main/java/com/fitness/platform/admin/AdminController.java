package com.fitness.platform.admin;

import com.fitness.platform.program.ProgramService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Pattern;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import java.math.BigDecimal;

@Validated
@RestController
@RequestMapping("/api/v1/admin")
@SecurityRequirement(name = "bearerAuth")
public class AdminController {
    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping("/users")
    public Page<AdminService.UserSummary> getUsers(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size
    ) {
        return adminService.getUsers(page, size);
    }

    @GetMapping("/programs")
    public Page<ProgramService.ProgramSummary> getPrograms(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "50") @Min(1) @Max(100) int size
    ) {
        return adminService.getPrograms(page, size);
    }

    @PostMapping("/programs")
    public ResponseEntity<ProgramService.ProgramSummary> createProgram(
            @Valid @RequestBody AdminProgramRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(adminService.createProgram(request.toServiceRequest()));
    }

    @GetMapping("/programs/{programId}")
    public AdminService.ProgramAdminDetails getProgram(@PathVariable long programId) {
        return adminService.getProgram(programId);
    }

    @PutMapping("/programs/{programId}")
    public ProgramService.ProgramSummary updateProgram(
            @PathVariable long programId,
            @Valid @RequestBody AdminProgramRequest request
    ) {
        return adminService.updateProgram(programId, request.toServiceRequest());
    }

    @DeleteMapping("/programs/{programId}")
    public ResponseEntity<Void> archiveProgram(@PathVariable long programId) {
        adminService.archiveProgram(programId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/programs/{programId}/workouts")
    public ResponseEntity<AdminService.ProgramWorkoutAdminDetails> createWorkout(
            @PathVariable long programId,
            @Valid @RequestBody ProgramWorkoutRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(adminService.createProgramWorkout(programId, new AdminService.ProgramWorkoutRequest(request.title())));
    }

    @DeleteMapping("/program-workouts/{workoutId}")
    public ResponseEntity<Void> deleteWorkout(@PathVariable long workoutId) {
        adminService.deleteProgramWorkout(workoutId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/exercises")
    public Page<AdminService.ExerciseSummary> getExercises(
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "50") @Min(1) @Max(100) int size
    ) {
        return adminService.getExercises(page, size);
    }

    @PostMapping("/exercises")
    public ResponseEntity<AdminService.ExerciseSummary> createExercise(@Valid @RequestBody ExerciseRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(
                adminService.createExercise(new AdminService.ExerciseRequest(
                        request.name(), request.technique(), request.mediaUrl()
                ))
        );
    }

    @PutMapping("/exercises/{exerciseId}")
    public AdminService.ExerciseSummary updateExercise(
            @PathVariable long exerciseId,
            @Valid @RequestBody ExerciseRequest request
    ) {
        return adminService.updateExercise(exerciseId, new AdminService.ExerciseRequest(
                request.name(), request.technique(), request.mediaUrl()
        ));
    }

    @DeleteMapping("/exercises/{exerciseId}")
    public ResponseEntity<Void> archiveExercise(@PathVariable long exerciseId) {
        adminService.archiveExercise(exerciseId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/program-workouts/{workoutId}/exercises")
    public ResponseEntity<AdminService.ProgramExerciseAdminDetails> assignExercise(
            @PathVariable long workoutId,
            @Valid @RequestBody AssignmentRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(adminService.assignExercise(
                workoutId, new AdminService.ExerciseAssignmentRequest(
                        request.exerciseId(), request.sets(), request.reps(), request.restSeconds(),
                        request.recommendedWeightKg()
                )
        ));
    }

    @PutMapping("/program-exercises/{assignmentId}")
    public AdminService.ProgramExerciseAdminDetails updateAssignment(
            @PathVariable long assignmentId,
            @Valid @RequestBody AssignmentUpdateRequest request
    ) {
        return adminService.updateAssignment(assignmentId, new AdminService.ExerciseAssignmentUpdateRequest(
                request.sets(), request.reps(), request.restSeconds(), request.recommendedWeightKg()
        ));
    }

    @DeleteMapping("/program-exercises/{assignmentId}")
    public ResponseEntity<Void> deleteAssignment(@PathVariable long assignmentId) {
        adminService.deleteAssignment(assignmentId);
        return ResponseEntity.noContent().build();
    }
}

record AdminProgramRequest(
        @NotBlank @Size(max = 180) String title,
        @NotBlank @Size(max = 10000) String description,
        @Size(max = 2048) @Pattern(regexp = "https://\\S+") String coverUrl,
        @NotNull com.fitness.platform.program.Difficulty difficulty,
        @NotNull @Min(1) @Max(104) Integer durationWeeks,
        @NotNull com.fitness.platform.program.AccessType accessType,
        @NotNull @Min(0) @Max(100000) Integer priceStars,
        boolean published
) {
    AdminService.ProgramRequest toServiceRequest() {
        return new AdminService.ProgramRequest(title, description, coverUrl, difficulty, durationWeeks,
                accessType, priceStars, published);
    }
}

record ProgramWorkoutRequest(@NotBlank @Size(max = 180) String title) {
}

record ExerciseRequest(
        @NotBlank @Size(max = 180) String name,
        @NotBlank @Size(max = 5000) String technique,
        @Size(max = 2048) @Pattern(regexp = "https://\\S+") String mediaUrl
) {
}

record AssignmentRequest(
        @Positive long exerciseId,
        @NotNull @Min(1) @Max(30) Integer sets,
        @NotBlank @Size(max = 40) String reps,
        @NotNull @Min(0) @Max(3600) Integer restSeconds,
        @DecimalMin("0.00") @DecimalMax("9999.99") BigDecimal recommendedWeightKg
) {
}

record AssignmentUpdateRequest(
        @NotNull @Min(1) @Max(30) Integer sets,
        @NotBlank @Size(max = 40) String reps,
        @NotNull @Min(0) @Max(3600) Integer restSeconds,
        @DecimalMin("0.00") @DecimalMax("9999.99") BigDecimal recommendedWeightKg
) {
}
