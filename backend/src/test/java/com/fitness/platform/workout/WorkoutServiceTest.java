package com.fitness.platform.workout;

import com.fitness.platform.program.AccessType;
import com.fitness.platform.program.ProgramPurchaseRepository;
import com.fitness.platform.program.ProgramWorkout;
import com.fitness.platform.program.ProgramWorkoutRepository;
import com.fitness.platform.program.WorkoutProgram;
import com.fitness.platform.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WorkoutServiceTest {
    @Mock
    private WorkoutRepository workoutRepository;
    @Mock
    private ProgramWorkoutRepository programWorkoutRepository;
    @Mock
    private ProgramPurchaseRepository purchaseRepository;
    @Mock
    private UserRepository userRepository;
    @Mock
    private ProgramWorkout template;
    @Mock
    private WorkoutProgram program;

    @InjectMocks
    private WorkoutService workoutService;

    @Test
    void deniesStartingPaidWorkoutWithoutPurchase() {
        when(programWorkoutRepository.findByIdWithExercises(4L)).thenReturn(Optional.of(template));
        when(template.getProgram()).thenReturn(program);
        when(program.isPublished()).thenReturn(true);
        when(program.getAccessType()).thenReturn(AccessType.PAID);
        when(program.getId()).thenReturn(9L);
        when(purchaseRepository.existsByUser_IdAndProgram_Id(12L, 9L)).thenReturn(false);

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> workoutService.startWorkout(12L, 4L));

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
        verify(userRepository, never()).findById(12L);
        verify(workoutRepository, never()).save(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void requiresBothDatesForFilteredHistory() {
        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> workoutService.getWorkoutHistory(12L, LocalDate.now(), null));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verify(workoutRepository, never()).findAllByUser_IdAndCompletedAtIsNotNullOrderByCompletedAtDesc(12L);
    }
}
