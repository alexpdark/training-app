package com.fitness.platform.workout;

import com.fitness.platform.program.AccessType;
import com.fitness.platform.program.ProgramPurchase;
import com.fitness.platform.program.ProgramPurchaseRepository;
import com.fitness.platform.program.ProgramWorkout;
import com.fitness.platform.program.ProgramWorkoutRepository;
import com.fitness.platform.program.WorkoutProgram;
import com.fitness.platform.user.UserRepository;
import com.fitness.platform.user.User;
import com.fitness.platform.user.UserProfile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;
import java.time.LocalDate;
import java.time.Instant;
import java.time.ZoneId;
import java.time.LocalDateTime;
import java.util.List;
import org.mockito.ArgumentCaptor;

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
    @Mock
    private User user;
    @Mock
    private UserProfile profile;

    @InjectMocks
    private WorkoutService workoutService;

    @Test
    void deniesStartingPaidWorkoutWithoutPurchase() {
        arrangePaidWorkout();
        when(purchaseRepository.findActivePurchaseForUpdate(12L, 9L)).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> workoutService.startWorkout(12L, 4L));

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
        verify(userRepository, never()).findByIdForUpdate(12L);
        verify(workoutRepository, never()).save(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void deniesStartingPaidWorkoutAfterPurchaseWasRevoked() {
        arrangePaidWorkout();
        when(purchaseRepository.findActivePurchaseForUpdate(12L, 9L)).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> workoutService.startWorkout(12L, 4L));

        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
        verify(purchaseRepository).findActivePurchaseForUpdate(12L, 9L);
    }

    @Test
    void permitsStartingPaidWorkoutWithActivePurchase() {
        arrangePaidWorkout();
        when(purchaseRepository.findActivePurchaseForUpdate(12L, 9L))
                .thenReturn(Optional.of(org.mockito.Mockito.mock(ProgramPurchase.class)));
        when(userRepository.findByIdForUpdate(12L)).thenReturn(Optional.of(user));
        when(workoutRepository.existsByUser_IdAndCompletedAtIsNull(12L)).thenReturn(false);
        when(template.getExercises()).thenReturn(List.of());
        Workout savedWorkout = org.mockito.Mockito.mock(Workout.class);
        when(savedWorkout.getId()).thenReturn(51L);
        when(savedWorkout.getProgramWorkout()).thenReturn(template);
        when(savedWorkout.getTitleSnapshot()).thenReturn("Workout");
        when(savedWorkout.getSource()).thenReturn(WorkoutSource.PROGRAM);
        when(savedWorkout.getStartedAt()).thenReturn(Instant.now());
        when(savedWorkout.getExercises()).thenReturn(List.of());
        when(savedWorkout.getNotes()).thenReturn(List.of());
        when(template.getId()).thenReturn(4L);
        when(template.getTitle()).thenReturn("Workout");
        when(workoutRepository.save(org.mockito.ArgumentMatchers.any(Workout.class))).thenReturn(savedWorkout);

        WorkoutService.WorkoutResponse response = workoutService.startWorkout(12L, 4L);

        assertEquals(51L, response.id());
        verify(workoutRepository).save(org.mockito.ArgumentMatchers.any(Workout.class));
    }

    @Test
    void filtersWorkoutHistoryUsingUserLocalDayBoundaries() {
        when(userRepository.findById(12L)).thenReturn(Optional.of(user));
        when(user.getProfile()).thenReturn(profile);
        when(profile.getTimezone()).thenReturn("Europe/Minsk");
        LocalDate day = LocalDate.of(2026, 12, 21);
        when(workoutRepository
                .findAllByUser_IdAndCompletedAtIsNotNullAndCompletedAtGreaterThanEqualAndCompletedAtLessThanOrderByCompletedAtDesc(
                        org.mockito.ArgumentMatchers.eq(12L), org.mockito.ArgumentMatchers.any(),
                        org.mockito.ArgumentMatchers.any()))
                .thenReturn(List.of());

        workoutService.getWorkoutHistory(12L, day, day);

        ArgumentCaptor<Instant> from = ArgumentCaptor.forClass(Instant.class);
        ArgumentCaptor<Instant> to = ArgumentCaptor.forClass(Instant.class);
        verify(workoutRepository)
                .findAllByUser_IdAndCompletedAtIsNotNullAndCompletedAtGreaterThanEqualAndCompletedAtLessThanOrderByCompletedAtDesc(
                        org.mockito.ArgumentMatchers.eq(12L), from.capture(), to.capture());
        assertEquals(day.atStartOfDay(ZoneId.of("Europe/Minsk")).toInstant(), from.getValue());
        assertEquals(day.plusDays(1).atStartOfDay(ZoneId.of("Europe/Minsk")).toInstant(), to.getValue());
        assertEquals(Instant.parse("2026-12-20T22:00:00Z"),
                LocalDateTime.of(2026, 12, 21, 1, 0).atZone(ZoneId.of("Europe/Minsk")).toInstant());
    }

    private void arrangePaidWorkout() {
        when(programWorkoutRepository.findByIdWithExercises(4L)).thenReturn(Optional.of(template));
        when(template.getProgram()).thenReturn(program);
        when(program.isPublished()).thenReturn(true);
        when(program.getAccessType()).thenReturn(AccessType.PAID);
        when(program.getId()).thenReturn(9L);
    }

    @Test
    void requiresBothDatesForFilteredHistory() {
        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> workoutService.getWorkoutHistory(12L, LocalDate.now(), null));

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verify(workoutRepository, never()).findAllByUser_IdAndCompletedAtIsNotNullOrderByCompletedAtDesc(12L);
    }
}
