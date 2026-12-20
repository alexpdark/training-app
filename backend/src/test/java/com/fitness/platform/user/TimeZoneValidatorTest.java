package com.fitness.platform.user;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TimeZoneValidatorTest {
    private final TimeZoneValidator validator = new TimeZoneValidator();

    @Test
    void acceptsIanaTimezonesAndRejectsUnknownZones() {
        assertTrue(validator.isValid("Europe/Minsk", null));
        assertTrue(validator.isValid("UTC", null));
        assertFalse(validator.isValid("Not/A-Timezone", null));
        assertTrue(validator.isValid(null, null));
    }
}