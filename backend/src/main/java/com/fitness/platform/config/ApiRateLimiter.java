package com.fitness.platform.config;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;

@Component
public class ApiRateLimiter {
    private static final int MAX_BUCKETS = 10_000;
    private final ConcurrentHashMap<String, Window> windows = new ConcurrentHashMap<>();
    private final int authIpPerMinute;
    private final int authUserPerHour;
    private final int refreshIpPerMinute;
    private final int refreshUserPerHour;
    private final int purchaseIpPerHour;
    private final int purchaseUserPerHour;

    public ApiRateLimiter(
            @Value("${app.rate-limit.auth-ip-per-minute:10}") int authIpPerMinute,
            @Value("${app.rate-limit.auth-user-per-hour:60}") int authUserPerHour,
            @Value("${app.rate-limit.refresh-ip-per-minute:30}") int refreshIpPerMinute,
            @Value("${app.rate-limit.refresh-user-per-hour:120}") int refreshUserPerHour,
            @Value("${app.rate-limit.purchase-ip-per-hour:20}") int purchaseIpPerHour,
            @Value("${app.rate-limit.purchase-user-per-hour:5}") int purchaseUserPerHour) {
        this.authIpPerMinute = authIpPerMinute;
        this.authUserPerHour = authUserPerHour;
        this.refreshIpPerMinute = refreshIpPerMinute;
        this.refreshUserPerHour = refreshUserPerHour;
        this.purchaseIpPerHour = purchaseIpPerHour;
        this.purchaseUserPerHour = purchaseUserPerHour;
        if (authIpPerMinute < 1 || authUserPerHour < 1 || refreshIpPerMinute < 1
                || refreshUserPerHour < 1 || purchaseIpPerHour < 1 || purchaseUserPerHour < 1) {
            throw new IllegalArgumentException("Rate limits must be positive");
        }
    }

    public String clientIp(HttpServletRequest request) {
        String realIp = request.getHeader("X-Real-IP");
        return realIp == null || realIp.isBlank() ? request.getRemoteAddr() : realIp.trim();
    }

    public void checkAuthIp(String ip) {
        check("auth:ip:" + ip, authIpPerMinute, Duration.ofMinutes(1));
    }

    public void checkAuthUser(long userId) {
        check("auth:user:" + userId, authUserPerHour, Duration.ofHours(1));
    }

    public void checkRefreshIp(String ip) {
        check("refresh:ip:" + ip, refreshIpPerMinute, Duration.ofMinutes(1));
    }

    public void checkRefreshUser(long userId) {
        check("refresh:user:" + userId, refreshUserPerHour, Duration.ofHours(1));
    }

    public void checkPurchaseIp(String ip) {
        check("purchase:ip:" + ip, purchaseIpPerHour, Duration.ofHours(1));
    }

    public void checkPurchaseUser(long userId) {
        check("purchase:user:" + userId, purchaseUserPerHour, Duration.ofHours(1));
    }

    private void check(String key, int limit, Duration window) {
        long now = System.currentTimeMillis();
        long windowMillis = window.toMillis();
        AtomicBoolean exceeded = new AtomicBoolean();
        windows.compute(key, (ignored, current) -> {
            if (current == null || now - current.startedAt() >= windowMillis) return new Window(now, 1);
            if (current.count() >= limit) {
                exceeded.set(true);
                return current;
            }
            return new Window(current.startedAt(), current.count() + 1);
        });
        if (exceeded.get()) {
            throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Too many requests; try again later");
        }
        if (windows.size() > MAX_BUCKETS) {
            windows.entrySet().removeIf(entry -> now - entry.getValue().startedAt() > Duration.ofHours(1).toMillis());
            int overflow = windows.size() - MAX_BUCKETS;
            if (overflow > 0) windows.keySet().stream().limit(overflow).forEach(windows::remove);
        }
    }

    private record Window(long startedAt, int count) {
    }
}