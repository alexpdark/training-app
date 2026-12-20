package com.fitness.platform.auth;

import com.fitness.platform.user.User;
import com.fitness.platform.user.UserRepository;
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
import java.util.function.LongConsumer;

@Service
public class AuthService {
    private final TelegramInitDataVerifier verifier;
    private final UserRepository userRepository;
    private final JwtEncoder jwtEncoder;
    private final RefreshTokenRepository refreshTokenRepository;
    private final String botToken;
    private final String issuer;
    private final Duration expiration;
    private final Duration refreshExpiration;
    private final SecureRandom secureRandom = new SecureRandom();

    public AuthService(TelegramInitDataVerifier verifier,
                       UserRepository userRepository,
                       JwtEncoder jwtEncoder,
                       RefreshTokenRepository refreshTokenRepository,
                       @Value("${app.telegram.bot-token}") String botToken,
                       @Value("${app.jwt.issuer}") String issuer,
                       @Value("${app.jwt.expiration}") Duration expiration,
                       @Value("${app.jwt.refresh-expiration:P30D}") Duration refreshExpiration) {
        this.verifier = verifier;
        this.userRepository = userRepository;
        this.jwtEncoder = jwtEncoder;
        this.refreshTokenRepository = refreshTokenRepository;
        this.botToken = botToken;
        this.issuer = issuer;
        this.expiration = expiration;
        this.refreshExpiration = refreshExpiration;
    }

    @Transactional
    public AuthResponse authenticate(String initData) {
        return authenticate(initData, ignored -> { });
    }

    @Transactional
    public AuthResponse authenticate(String initData, LongConsumer userRateLimit) {
        TelegramUserData telegramUser = verifier.verify(initData, botToken);
        User user = userRepository.findByTelegramUserId(telegramUser.id())
                .orElseGet(() -> userRepository.save(User.create(telegramUser.id())));
        userRateLimit.accept(user.getId());
        return issueSession(user);
    }

    @Transactional(noRollbackFor = ResponseStatusException.class)
    public AuthResponse refresh(String rawRefreshToken) {
        return refresh(rawRefreshToken, ignored -> { });
    }

    @Transactional(noRollbackFor = ResponseStatusException.class)
    public AuthResponse refresh(String rawRefreshToken, LongConsumer userRateLimit) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) {
            throw unauthorizedRefreshToken();
        }

        Instant now = Instant.now();
        RefreshToken oldToken = refreshTokenRepository.findByTokenHashForUpdate(hash(rawRefreshToken))
                .orElseThrow(AuthService::unauthorizedRefreshToken);
        long userId = oldToken.getUser().getId();
        if (oldToken.getRevokedAt() != null) {
            refreshTokenRepository.revokeAllActiveByUserId(userId, now);
            throw unauthorizedRefreshToken();
        }
        if (!oldToken.getExpiresAt().isAfter(now)) {
            oldToken.revoke(now);
            throw unauthorizedRefreshToken();
        }

        User user = userRepository.findById(userId).orElseThrow(AuthService::unauthorizedRefreshToken);
        userRateLimit.accept(userId);
        String rawReplacement = generateRefreshToken();
        RefreshToken replacement = refreshTokenRepository.saveAndFlush(new RefreshToken(
                user, hash(rawReplacement), now.plus(refreshExpiration)
        ));
        oldToken.replaceWith(replacement, now);
        return issueAccessToken(user, rawReplacement);
    }

    @Transactional
    public void logout(String rawRefreshToken) {
        if (rawRefreshToken == null || rawRefreshToken.isBlank()) return;
        refreshTokenRepository.findByTokenHashForUpdate(hash(rawRefreshToken))
                .ifPresent(token -> token.revoke(Instant.now()));
    }

    private AuthResponse issueSession(User user) {
        Instant now = Instant.now();
        String rawRefreshToken = generateRefreshToken();
        refreshTokenRepository.saveAndFlush(new RefreshToken(
                user, hash(rawRefreshToken), now.plus(refreshExpiration)
        ));
        return issueAccessToken(user, rawRefreshToken);
    }

    private AuthResponse issueAccessToken(User user, String rawRefreshToken) {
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
        return new AuthResponse(token, rawRefreshToken, "Bearer", expiresAt, user.getProfile() != null);
    }

    private String generateRefreshToken() {
        byte[] value = new byte[32];
        secureRandom.nextBytes(value);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(value);
    }

    private String hash(String rawRefreshToken) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(rawRefreshToken.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available", exception);
        }
    }

    private static ResponseStatusException unauthorizedRefreshToken() {
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Refresh token is invalid or expired");
    }
}
