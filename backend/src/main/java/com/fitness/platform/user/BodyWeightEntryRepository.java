package com.fitness.platform.user;

import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface BodyWeightEntryRepository extends JpaRepository<BodyWeightEntry, Long> {
    List<BodyWeightEntry> findAllByUserIdOrderByMeasuredOnDesc(long userId);
    boolean existsByUserIdAndMeasuredOn(long userId, LocalDate measuredOn);
    java.util.Optional<BodyWeightEntry> findByUserIdAndMeasuredOn(long userId, LocalDate measuredOn);
    java.util.Optional<BodyWeightEntry> findFirstByUserIdOrderByMeasuredOnDesc(long userId);
}
