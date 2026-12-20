package com.fitness.platform.auth;

import java.time.Instant;

public record AuthResponse(String accessToken, String refreshToken, String tokenType,
                           Instant expiresAt, boolean profileComplete) {
}
