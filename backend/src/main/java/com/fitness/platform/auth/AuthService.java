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

import java.time.Instant;
import java.time.Duration;

@Service
public class AuthService {
    private final TelegramInitDataVerifier verifier;
    private final UserRepository userRepository;
    private final JwtEncoder jwtEncoder;
    private final String botToken;
    private final String issuer;
    private final Duration expiration;

    public AuthService(TelegramInitDataVerifier verifier,
                       UserRepository userRepository,
                       JwtEncoder jwtEncoder,
                       @Value("${app.telegram.bot-token}") String botToken,
                       @Value("${app.jwt.issuer}") String issuer,
                       @Value("${app.jwt.expiration}") Duration expiration) {
        this.verifier = verifier;
        this.userRepository = userRepository;
        this.jwtEncoder = jwtEncoder;
        this.botToken = botToken;
        this.issuer = issuer;
        this.expiration = expiration;
    }

    @Transactional
    public AuthResponse authenticate(String initData) {
        TelegramUserData telegramUser = verifier.verify(initData, botToken);
        User user = userRepository.findByTelegramUserId(telegramUser.id())
                .orElseGet(() -> userRepository.save(User.create(telegramUser.id())));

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
        return new AuthResponse(token, "Bearer", expiresAt, user.getProfile() != null);
    }
}
