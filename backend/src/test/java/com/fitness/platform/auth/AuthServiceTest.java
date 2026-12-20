package com.fitness.platform.auth;

import com.fitness.platform.user.User;
import com.fitness.platform.user.UserRepository;
import com.fitness.platform.user.UserRole;
import com.fitness.platform.config.ApiRateLimiter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {
    @Mock
    private TelegramInitDataVerifier verifier;
    @Mock
    private UserRepository userRepository;
    @Mock
    private JwtEncoder jwtEncoder;
    @Mock
    private RefreshTokenRepository refreshTokenRepository;
    @Mock
    private ApiRateLimiter rateLimiter;
    @Mock
    private User user;
    @Mock
    private Jwt jwt;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(verifier, userRepository, jwtEncoder, refreshTokenRepository, rateLimiter,
                "bot-token", "fitness-platform-api", Duration.ofMinutes(30), Duration.ofDays(30));
        lenient().when(user.getId()).thenReturn(5L);
        lenient().when(user.getRole()).thenReturn(UserRole.USER);
        lenient().when(jwtEncoder.encode(any(JwtEncoderParameters.class))).thenReturn(jwt);
        lenient().when(jwt.getTokenValue()).thenReturn("access-token");
        lenient().when(refreshTokenRepository.saveAndFlush(any(RefreshToken.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void telegramLoginIssuesRefreshToken() {
        when(verifier.verify("init-data", "bot-token")).thenReturn(new TelegramUserData(77L));
        when(userRepository.findByTelegramUserId(77L)).thenReturn(Optional.of(user));

        AuthResponse response = authService.authenticate("init-data");

        assertEquals("access-token", response.accessToken());
        assertEquals(43, response.refreshToken().length());
        verify(refreshTokenRepository).save(any(RefreshToken.class));
    }

    @Test
    void refreshRotatesTokenAndLinksTheOldTokenToItsReplacement() {
        RefreshToken oldToken = new RefreshToken(user, hash("old-refresh"), Instant.now().plusSeconds(3600));
        when(refreshTokenRepository.findByTokenHashForUpdate(hash("old-refresh"))).thenReturn(Optional.of(oldToken));
        when(userRepository.findById(5L)).thenReturn(Optional.of(user));

        AuthResponse response = authService.refresh("old-refresh");

        assertEquals("access-token", response.accessToken());
        assertNotEquals("old-refresh", response.refreshToken());
        assertEquals(43, response.refreshToken().length());
        assertNotNull(oldToken.getRevokedAt());
        assertNotNull(oldToken.getReplacedBy());
        ArgumentCaptor<RefreshToken> replacementCaptor = ArgumentCaptor.forClass(RefreshToken.class);
        verify(refreshTokenRepository).saveAndFlush(replacementCaptor.capture());
        assertNotEquals(response.refreshToken(), replacementCaptor.getValue().getTokenHash());
    }

    @Test
    void reuseOfRevokedRefreshTokenRevokesAllActiveTokensForUser() {
        RefreshToken revokedToken = new RefreshToken(user, hash("replayed"), Instant.now().plusSeconds(3600));
        revokedToken.revoke(Instant.now().minusSeconds(1));
        when(refreshTokenRepository.findByTokenHashForUpdate(hash("replayed")))
                .thenReturn(Optional.of(revokedToken));

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> authService.refresh("replayed"));

        assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatusCode());
        verify(refreshTokenRepository).revokeAllActiveByUserId(eq(5L), any(Instant.class));
    }

    @Test
    void expiredRefreshTokenIsRejectedAndRevoked() {
        RefreshToken expiredToken = new RefreshToken(user, hash("expired"), Instant.now().minusSeconds(1));
        when(refreshTokenRepository.findByTokenHashForUpdate(hash("expired"))).thenReturn(Optional.of(expiredToken));

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> authService.refresh("expired"));

        assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatusCode());
        assertNotNull(expiredToken.getRevokedAt());
    }

    @Test
    void logoutRevokesTheProvidedRefreshToken() {
        RefreshToken token = new RefreshToken(user, hash("logout"), Instant.now().plusSeconds(3600));
        when(refreshTokenRepository.findByTokenHashForUpdate(hash("logout"))).thenReturn(Optional.of(token));

        authService.logout("logout");

        assertNotNull(token.getRevokedAt());
    }

    private String hash(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }
    }
}