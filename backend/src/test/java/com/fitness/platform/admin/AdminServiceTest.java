package com.fitness.platform.admin;

import com.fitness.platform.program.Exercise;
import com.fitness.platform.program.ExerciseRepository;
import com.fitness.platform.program.ProgramExercise;
import com.fitness.platform.program.ProgramExerciseRepository;
import com.fitness.platform.program.ProgramWorkout;
import com.fitness.platform.program.ProgramWorkoutRepository;
import com.fitness.platform.program.WorkoutProgram;
import com.fitness.platform.program.WorkoutProgramRepository;
import com.fitness.platform.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AdminServiceTest {
    @Mock
    private UserRepository userRepository;
    @Mock
    private WorkoutProgramRepository programRepository;
    @Mock
    private ProgramWorkoutRepository workoutRepository;
    @Mock
    private ProgramExerciseRepository programExerciseRepository;
    @Mock
    private ExerciseRepository exerciseRepository;
    @Mock
    private WorkoutProgram program;

    private AdminService adminService;

    @BeforeEach
    void setUp() {
        adminService = new AdminService(userRepository, programRepository, workoutRepository,
                programExerciseRepository, exerciseRepository);
        lenient().when(programRepository.findById(9L)).thenReturn(Optional.of(program));
    }

    @Test
    void createsProgramWorkoutAfterHighestSequenceDespiteDeletedGap() {
        when(workoutRepository.findMaxSequenceNoByProgramId(9L)).thenReturn((short) 4);
        ProgramWorkout savedWorkout = org.mockito.Mockito.mock(ProgramWorkout.class);
        when(savedWorkout.getId()).thenReturn(31L);
        when(savedWorkout.getTitle()).thenReturn("New workout");
        when(savedWorkout.getSequenceNo()).thenReturn((short) 5);
        when(workoutRepository.save(any(ProgramWorkout.class))).thenReturn(savedWorkout);

        AdminService.ProgramWorkoutAdminDetails response = adminService.createProgramWorkout(9L,
                new AdminService.ProgramWorkoutRequest("New workout"));

        assertEquals(5, response.sequenceNo());
        ArgumentCaptor<ProgramWorkout> captor = ArgumentCaptor.forClass(ProgramWorkout.class);
        verify(workoutRepository).save(captor.capture());
        assertEquals(5, captor.getValue().getSequenceNo());
    }

    @Test
    void assignsExerciseAfterHighestSequenceDespiteDeletedGap() {
        ProgramWorkout workout = org.mockito.Mockito.mock(ProgramWorkout.class);
        Exercise exercise = org.mockito.Mockito.mock(Exercise.class);
        ProgramExercise savedAssignment = org.mockito.Mockito.mock(ProgramExercise.class);
        when(workoutRepository.findById(22L)).thenReturn(Optional.of(workout));
        when(exerciseRepository.findById(15L)).thenReturn(Optional.of(exercise));
        when(exercise.isActive()).thenReturn(true);
        when(programExerciseRepository.findMaxSequenceNoByProgramWorkoutId(22L)).thenReturn((short) 3);
        when(programExerciseRepository.save(any(ProgramExercise.class))).thenReturn(savedAssignment);
        when(savedAssignment.getExercise()).thenReturn(exercise);
        when(savedAssignment.getId()).thenReturn(18L);
        when(savedAssignment.getSequenceNo()).thenReturn((short) 4);
        when(exercise.getId()).thenReturn(15L);
        when(exercise.getName()).thenReturn("Squat");

        AdminService.ProgramExerciseAdminDetails response = adminService.assignExercise(22L,
                new AdminService.ExerciseAssignmentRequest(15L, 3, "8-12", 60, null));

        assertEquals(4, response.sequenceNo());
        ArgumentCaptor<ProgramExercise> captor = ArgumentCaptor.forClass(ProgramExercise.class);
        verify(programExerciseRepository).save(captor.capture());
        assertEquals(4, captor.getValue().getSequenceNo());
    }

    @Test
    void deletesProgramWorkoutWithoutDeletingWorkoutHistory() {
        ProgramWorkout template = org.mockito.Mockito.mock(ProgramWorkout.class);
        when(workoutRepository.findById(22L)).thenReturn(Optional.of(template));

        adminService.deleteProgramWorkout(22L);

        verify(workoutRepository).delete(template);
    }
}