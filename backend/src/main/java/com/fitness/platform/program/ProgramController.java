package com.fitness.platform.program;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;

import java.util.List;

@RestController
@RequestMapping("/api/v1/programs")
public class ProgramController {
    private final ProgramService programService;

    public ProgramController(ProgramService programService) {
        this.programService = programService;
    }

    @GetMapping
    public List<ProgramService.ProgramSummary> getPrograms(@RequestParam(required = false) AccessType access) {
        return programService.getPrograms(access);
    }

    @GetMapping("/{programId}")
    public ProgramService.ProgramDetails getProgram(@PathVariable long programId) {
        return programService.getProgram(programId);
    }

    @GetMapping("/{programId}/workouts")
    @SecurityRequirement(name = "bearerAuth")
    public List<ProgramService.ProgramWorkoutDetails> getProgramWorkouts(
            @AuthenticationPrincipal Jwt jwt,
            @PathVariable long programId
    ) {
        return programService.getProgramWorkouts(Long.parseLong(jwt.getSubject()), programId);
    }
}
