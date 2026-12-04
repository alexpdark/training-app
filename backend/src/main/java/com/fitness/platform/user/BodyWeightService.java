package com.fitness.platform.user;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;

@Service
public class BodyWeightService {
    private final UserRepository userRepository;
    private final BodyWeightEntryRepository entryRepository;

    public BodyWeightService(UserRepository userRepository, BodyWeightEntryRepository entryRepository) {
        this.userRepository = userRepository;
        this.entryRepository = entryRepository;
    }

    @Transactional(readOnly = true)
    public List<BodyWeightResponse> getEntries(long userId) {
        return entryRepository.findAllByUserIdOrderByMeasuredOnDesc(userId).stream()
                .map(BodyWeightResponse::from)
                .toList();
    }

    @Transactional
    public BodyWeightResponse addEntry(long userId, BodyWeightRequest request) {
        if (entryRepository.existsByUserIdAndMeasuredOn(userId, request.measuredOn())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "A weight entry already exists for this date");
        }
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        return BodyWeightResponse.from(entryRepository.save(
                new BodyWeightEntry(user, request.weightKg(), request.measuredOn())
        ));
    }
}
