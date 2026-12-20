package com.fitness.platform.user;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

import java.time.ZoneId;
import java.time.DateTimeException;

public class TimeZoneValidator implements ConstraintValidator<ValidTimeZone, String> {
    @Override
    public boolean isValid(String value, ConstraintValidatorContext context) {
        if (value == null) return true;
        try {
            ZoneId.of(value);
            return ZoneId.getAvailableZoneIds().contains(value);
        } catch (DateTimeException exception) {
            return false;
        }
    }
}