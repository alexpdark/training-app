package com.fitness.platform.user;

import com.fitness.platform.workout.WorkoutService;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/v1/stats")
@SecurityRequirement(name = "bearerAuth")
public class StatsController {
    private final WorkoutService workoutService;
    private final BodyWeightService bodyWeightService;

    public StatsController(WorkoutService workoutService, BodyWeightService bodyWeightService) {
        this.workoutService = workoutService;
        this.bodyWeightService = bodyWeightService;
    }

    @GetMapping("/summary")
    public WorkoutService.WorkoutSummary getSummary(@AuthenticationPrincipal Jwt jwt) {
        return workoutService.getSummary(userId(jwt));
    }

    @GetMapping("/records")
    public List<WorkoutService.PersonalRecord> getPersonalRecords(@AuthenticationPrincipal Jwt jwt) {
        return workoutService.getPersonalRecords(userId(jwt));
    }

    @GetMapping("/weight")
    public List<BodyWeightResponse> getWeightHistory(@AuthenticationPrincipal Jwt jwt) {
        return bodyWeightService.getEntries(userId(jwt));
    }

    private long userId(Jwt jwt) {
        return Long.parseLong(jwt.getSubject());
    }
}
