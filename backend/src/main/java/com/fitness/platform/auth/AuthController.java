package com.fitness.platform.auth;

import com.fitness.platform.config.ApiRateLimiter;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    private final AuthService authService;
    private final ApiRateLimiter rateLimiter;

    public AuthController(AuthService authService, ApiRateLimiter rateLimiter) {
        this.authService = authService;
        this.rateLimiter = rateLimiter;
    }

    @PostMapping("/telegram")
    public ResponseEntity<AuthResponse> authenticate(@Valid @RequestBody TelegramAuthRequest request,
                                                     HttpServletRequest httpRequest) {
        rateLimiter.checkAuthIp(rateLimiter.clientIp(httpRequest));
        return ResponseEntity.ok(authService.authenticate(request.initData()));
    }

    @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refresh(@Valid @RequestBody RefreshRequest request,
                                                HttpServletRequest httpRequest) {
        rateLimiter.checkRefreshIp(rateLimiter.clientIp(httpRequest));
        return ResponseEntity.ok(authService.refresh(request.refreshToken()));
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(@Valid @RequestBody RefreshRequest request) {
        authService.logout(request.refreshToken());
        return ResponseEntity.status(HttpStatus.NO_CONTENT).build();
    }

    public record TelegramAuthRequest(@NotBlank @Size(max = 8192) String initData) {
    }

    public record RefreshRequest(@NotBlank @Size(max = 128) String refreshToken) {
    }
}
