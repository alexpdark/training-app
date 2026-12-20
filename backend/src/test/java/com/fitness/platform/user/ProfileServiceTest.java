package com.fitness.platform.user;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ProfileServiceTest {
    @Mock
    private UserRepository userRepository;
    @Mock
    private UserProfileRepository profileRepository;
    @Mock
    private BodyWeightEntryRepository weightRepository;
    @Mock
    private User user;
    @Mock
    private UserProfile profile;

    @InjectMocks
    private ProfileService profileService;

    @Test
    void updatesProfileAndRecordsTodaysWeight() {
        ProfileRequest request = new ProfileRequest(
                "Alex", Gender.MALE, 30, 180, new BigDecimal("82.50"),
                TrainingGoal.STRENGTH, FitnessLevel.INTERMEDIATE
        );
        when(userRepository.findById(7L)).thenReturn(Optional.of(user));
        when(profileRepository.findById(7L)).thenReturn(Optional.of(profile));
        when(weightRepository.findByUserIdAndMeasuredOn(any(Long.class), any()))
                .thenReturn(Optional.empty());
        when(profile.getUserId()).thenReturn(7L);
        when(profile.getName()).thenReturn("Alex");
        when(profile.getGender()).thenReturn(Gender.MALE);
        when(profile.getAge()).thenReturn((short) 30);
        when(profile.getHeightCm()).thenReturn((short) 180);
        when(profile.getTrainingGoal()).thenReturn(TrainingGoal.STRENGTH);
        when(profile.getFitnessLevel()).thenReturn(FitnessLevel.INTERMEDIATE);
        when(profile.getTimezone()).thenReturn("Europe/Minsk");

        ProfileResponse response = profileService.saveProfile(7L, request);

        assertEquals(7L, response.userId());
        assertEquals(new BigDecimal("82.50"), response.weightKg());
        assertEquals(TrainingGoal.STRENGTH, response.trainingGoal());
        verify(profile).update("Alex", Gender.MALE, (short) 30, (short) 180,
                TrainingGoal.STRENGTH, FitnessLevel.INTERMEDIATE, "Europe/Minsk");
        verify(profileRepository).save(profile);
        verify(weightRepository).save(any(BodyWeightEntry.class));
    }
}
