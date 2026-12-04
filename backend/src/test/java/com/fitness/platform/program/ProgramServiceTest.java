package com.fitness.platform.program;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProgramServiceTest {
    @Mock
    private WorkoutProgramRepository programRepository;
    @Mock
    private ProgramWorkoutRepository workoutRepository;
    @Mock
    private ProgramPurchaseRepository purchaseRepository;
    @InjectMocks
    private ProgramService programService;

    @Test
    void deniesPaidProgramContentWithoutPurchase() {
        WorkoutProgram program = org.mockito.Mockito.mock(WorkoutProgram.class);
        when(program.getAccessType()).thenReturn(AccessType.PAID);
        when(programRepository.findByIdAndPublishedTrue(7L)).thenReturn(Optional.of(program));
        when(purchaseRepository.existsByUser_IdAndProgram_IdAndRevokedAtIsNull(12L, 7L)).thenReturn(false);

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> programService.getProgramWorkouts(12L, 7L));

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
        verify(workoutRepository, never()).findProgramWorkoutsWithExercises(7L);
    }
}
