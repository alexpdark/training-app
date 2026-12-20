package com.fitness.platform.user;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.PostMapping;

@RestController
@RequestMapping("/api/v1/profile")
@SecurityRequirement(name = "bearerAuth")
public class ProfileController {
    private final ProfileService profileService;
    private final BodyWeightService bodyWeightService;

    public ProfileController(ProfileService profileService, BodyWeightService bodyWeightService) {
        this.profileService = profileService;
        this.bodyWeightService = bodyWeightService;
    }

    @GetMapping
    public ProfileResponse getProfile(@AuthenticationPrincipal Jwt jwt) {
        return profileService.getProfile(userId(jwt));
    }

    @PutMapping
    public ProfileResponse saveProfile(@AuthenticationPrincipal Jwt jwt,
                                       @Valid @RequestBody ProfileRequest request) {
        return profileService.saveProfile(userId(jwt), request);
    }

    @GetMapping("/weight")
    public java.util.List<BodyWeightResponse> getWeightEntries(@AuthenticationPrincipal Jwt jwt) {
        return bodyWeightService.getEntries(userId(jwt));
    }

    @PostMapping("/weight")
    public BodyWeightResponse addWeightEntry(@AuthenticationPrincipal Jwt jwt,
                                             @Valid @RequestBody BodyWeightRequest request) {
        return bodyWeightService.addEntry(userId(jwt), request);
    }

    private long userId(Jwt jwt) {
        return Long.parseLong(jwt.getSubject());
    }
}

record BodyWeightRequest(
        @NotNull @DecimalMin("20.00") @DecimalMax("500.00") java.math.BigDecimal weightKg,
        @NotNull java.time.LocalDate measuredOn
) {
}

record BodyWeightResponse(long id, java.math.BigDecimal weightKg, java.time.LocalDate measuredOn) {
    static BodyWeightResponse from(BodyWeightEntry entry) {
        return new BodyWeightResponse(entry.getId(), entry.getWeightKg(), entry.getMeasuredOn());
    }
}

record ProfileRequest(
        @NotBlank @Size(max = 120) String name,
        @NotNull Gender gender,
        @NotNull @Min(13) @Max(120) Integer age,
        @NotNull @Min(80) @Max(250) Integer heightCm,
        @NotNull @DecimalMin("20.00") @DecimalMax("500.00") java.math.BigDecimal weightKg,
        @NotNull TrainingGoal trainingGoal,
        @NotNull FitnessLevel fitnessLevel,
        @ValidTimeZone String timezone
) {
    ProfileRequest(String name, Gender gender, Integer age, Integer heightCm,
                   java.math.BigDecimal weightKg, TrainingGoal trainingGoal, FitnessLevel fitnessLevel) {
        this(name, gender, age, heightCm, weightKg, trainingGoal, fitnessLevel, null);
    }
}

record ProfileResponse(
        long userId,
        String name,
        Gender gender,
        short age,
        short heightCm,
        java.math.BigDecimal weightKg,
        TrainingGoal trainingGoal,
        FitnessLevel fitnessLevel,
        String timezone
) {
    static ProfileResponse from(UserProfile profile, java.math.BigDecimal weightKg) {
        return new ProfileResponse(profile.getUserId(), profile.getName(), profile.getGender(),
                profile.getAge(), profile.getHeightCm(), weightKg, profile.getTrainingGoal(),
                profile.getFitnessLevel(), profile.getTimezone());
    }
}
