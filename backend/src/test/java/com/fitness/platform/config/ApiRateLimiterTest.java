package com.fitness.platform.config;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ApiRateLimiterTest {
    @Test
    void enforcesSeparateIpAndUserLimits() {
        ApiRateLimiter limiter = new ApiRateLimiter(1, 1, 1, 1, 1, 1);
        limiter.checkAuthIp("192.0.2.1");
        limiter.checkAuthUser(7L);

        ResponseStatusException ipLimit = assertThrows(ResponseStatusException.class,
                () -> limiter.checkAuthIp("192.0.2.1"));
        ResponseStatusException userLimit = assertThrows(ResponseStatusException.class,
                () -> limiter.checkAuthUser(7L));

        assertEquals(HttpStatus.TOO_MANY_REQUESTS, ipLimit.getStatusCode());
        assertEquals(HttpStatus.TOO_MANY_REQUESTS, userLimit.getStatusCode());
    }
}