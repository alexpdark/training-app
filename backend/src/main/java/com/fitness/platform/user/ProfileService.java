package com.fitness.platform.user;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.time.ZoneId;

@Service
public class ProfileService {
    private final UserRepository userRepository;
    private final UserProfileRepository profileRepository;
    private final BodyWeightEntryRepository weightRepository;

    public ProfileService(UserRepository userRepository, UserProfileRepository profileRepository,
                          BodyWeightEntryRepository weightRepository) {
        this.userRepository = userRepository;
        this.profileRepository = profileRepository;
        this.weightRepository = weightRepository;
    }

    @Transactional(readOnly = true)
    public ProfileResponse getProfile(long userId) {
        UserProfile profile = profileRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Profile is not completed"));
        return ProfileResponse.from(profile, weightRepository.findFirstByUserIdOrderByMeasuredOnDesc(userId)
                .map(BodyWeightEntry::getWeightKg).orElse(null));
    }

    @Transactional
    public ProfileResponse saveProfile(long userId, ProfileRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found"));
        UserProfile profile = profileRepository.findById(userId).orElse(null);
        String timezone = request.timezone() == null
                ? (profile == null ? "UTC" : profile.getTimezone())
                : request.timezone();
        if (profile == null) {
            profile = new UserProfile(user, request.name().trim(), request.gender(),
                    request.age().shortValue(), request.heightCm().shortValue(),
                    request.trainingGoal(), request.fitnessLevel(), timezone);
        } else {
            profile.update(request.name().trim(), request.gender(), request.age().shortValue(),
                    request.heightCm().shortValue(), request.trainingGoal(), request.fitnessLevel(), timezone);
        }
        profileRepository.save(profile);
        LocalDate today = LocalDate.now(ZoneId.of(profile.getTimezone()));
        BodyWeightEntry weightEntry = weightRepository.findByUserIdAndMeasuredOn(userId, today)
                .orElseGet(() -> new BodyWeightEntry(user, request.weightKg(), today));
        weightEntry.updateWeight(request.weightKg());
        weightRepository.save(weightEntry);
        return ProfileResponse.from(profile, request.weightKg());
    }
}
