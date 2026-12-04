package com.fitness.platform.program;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface WorkoutProgramRepository extends JpaRepository<WorkoutProgram, Long> {
    List<WorkoutProgram> findAllByPublishedTrueOrderById();
    List<WorkoutProgram> findAllByPublishedTrueAndAccessTypeOrderById(AccessType accessType);
    Optional<WorkoutProgram> findByIdAndPublishedTrue(long id);
    long countById(long id);
    Page<WorkoutProgram> findAllByOrderById(Pageable pageable);
}
