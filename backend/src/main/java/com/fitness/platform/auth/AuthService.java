package com.fitness.platform.auth;

import com.fitness.platform.user.User;
import com.fitness.platform.user.UserRepository;
import com.fitness.platform.config.ApiRateLimiter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.time.Duration;
import java.util.Base64;
import java.util.HexFormat;

@Service
public class AuthService {
    private final TelegramInitDataVerifier verifier;
    private final UserRepository userRepository;
    private final JwtEncoder jwtEncoder;
    private final RefreshTokenRepository refreshTokenRepository;
    private final ApiRateLimiter rateLimiter;
    private final String botToken;
    private final String issuer;
    private final Duration expiration;
    private final Duration refreshExpiration;
    private final SecureRandom secureRandom = new SecureRandom();

    public AuthService(TelegramInitDataVerifier verifier,
                       UserRepository userRepository,
                       JwtEncoder jwtEncoder,
                       RefreshTokenRepository refreshTokenRepository,
                       ApiRateLimiter rateLimiter,
                       @Value("${app.telegram.bot-token}") String botToken,
                       @Value("${app.jwt.issuer}") String issuer,
                       @Value("${app.jwt.expiration}") Duration expiration,
                       @Value("${app.jwt.refresh-expiration:P30D}") Duration refreshExpiration) {
        this.verifier = verifier;
        this.userRepository = userRepository;
        this.jwtEncoder = jwtEncoder;
        this.refreshTokenRepository = refreshTokenRepository;
        this.rateLimiter = rateLimiter;
        this.botToken = botToken;
        this.issuer = issuer;
        this.expiration = expiration;
        this.refreshExpiration = refreshExpiration;
    }

    @Transactional
    public AuthResponse authenticate(String initData) {
        TelegramUserData telegramUser = verifier.verify(initData, botToken);
        User user = userRepository.findByTelegramUserId(telegramUser.id())
                .orElseGet(() -> userRepository.save(User.create(telegramUser.id())));
        rateLimiter.checkAuthUser(user.getId());

        return issueTokens(user);
    }

    @Transactional(noRollbackFor = ResponseStatusException.class)
    public AuthResponse refresh(String rawRefreshToken) {
        RefreshToken oldToken = refreshTokenRepository.findByTokenHashForUpdate(hash(rawRefreshToken))
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid refresh token"));
        Instant now = Instant.now();
        long userId = oldToken.getUser().getId();
        rateLimiter.checkRefreshUser(userId);
        if (oldToken.getRevokedAt() != null) {
            refreshTokenRepository.revokeAllActiveByUserId(userId, now);
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Refresh token reuse detected");
        }
        if (!oldToken.getExpiresAt().isAfter(now)) {
            oldToken.revoke(now);
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Refresh token has expired");
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User no longer exists"));
        String replacementValue = newRefreshToken();
        RefreshToken replacement = refreshTokenRepository.saveAndFlush(new RefreshToken(
                user, hash(replacementValue), now.plus(refreshExpiration)
        ));
        oldToken.replaceWith(replacement, now);
        return issueTokens(user, replacementValue);
    }

    @Transactional
    public void logout(String rawRefreshToken) {
        refreshTokenRepository.findByTokenHashForUpdate(hash(rawRefreshToken))
                .ifPresent(token -> token.revoke(Instant.now()));
    }

    private AuthResponse issueTokens(User user) {
        String refreshToken = newRefreshToken();
        refreshTokenRepository.save(new RefreshToken(
                user, hash(refreshToken), Instant.now().plus(refreshExpiration)
        ));
        return issueTokens(user, refreshToken);
    }

    private AuthResponse issueTokens(User user, String refreshToken) {
        Instant issuedAt = Instant.now();
        Instant expiresAt = issuedAt.plus(expiration);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .issuedAt(issuedAt)
                .expiresAt(expiresAt)
                .subject(user.getId().toString())
                .claim("role", user.getRole().name())
                .build();
        String token = jwtEncoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims
        )).getTokenValue();
        return new AuthResponse(token, refreshToken, "Bearer", expiresAt, user.getProfile() != null);
    }

    private String newRefreshToken() {
        byte[] value = new byte[32];
        secureRandom.nextBytes(value);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(value);
    }

    private String hash(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable", exception);
        }
    }
}
