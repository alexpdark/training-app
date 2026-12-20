package com.fitness.platform.auth;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
public class AuthController {
    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/telegram")
    public ResponseEntity<AuthResponse> authenticate(@Valid @RequestBody TelegramAuthRequest request) {
        return ResponseEntity.ok(authService.authenticate(request.initData()));
    }

    public record TelegramAuthRequest(@NotBlank @Size(max = 8192) String initData) {
    }
}
