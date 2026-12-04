package com.fitness.platform.auth;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fitness.platform.common.ServiceNotConfiguredException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.HexFormat;
import java.util.Map;
import java.util.TreeMap;

@Component
public class TelegramInitDataVerifier {
    private static final String HMAC_SHA256 = "HmacSHA256";
    private static final Duration ALLOWED_FUTURE_SKEW = Duration.ofSeconds(30);

    private final ObjectMapper objectMapper;
    private final Clock clock;
    private final Duration maxAge;

    @Autowired
    public TelegramInitDataVerifier(ObjectMapper objectMapper,
                                    @Value("${app.telegram.init-data-max-age}") Duration maxAge) {
        this(objectMapper, maxAge, Clock.systemUTC());
    }

    TelegramInitDataVerifier(ObjectMapper objectMapper, Duration maxAge, Clock clock) {
        this.objectMapper = objectMapper;
        this.maxAge = maxAge;
        this.clock = clock;
    }

    public TelegramUserData verify(String initData, String botToken) {
        if (botToken == null || botToken.isBlank()) {
            throw new ServiceNotConfiguredException("Telegram bot token is not configured");
        }
        if (initData == null || initData.isBlank() || initData.length() > 8192) {
            throw invalidInitData();
        }

        Map<String, String> fields = parseFields(initData);
        String providedHash = fields.remove("hash");
        if (providedHash == null || !providedHash.matches("[0-9a-fA-F]{64}")) {
            throw invalidInitData();
        }

        String dataCheckString = fields.entrySet().stream()
                .map(entry -> entry.getKey() + "=" + entry.getValue())
                .collect(java.util.stream.Collectors.joining("\n"));
        byte[] expectedHash = hmac(telegramSecret(botToken), dataCheckString);
        byte[] actualHash;
        try {
            actualHash = HexFormat.of().parseHex(providedHash);
        } catch (IllegalArgumentException exception) {
            throw invalidInitData();
        }
        if (!MessageDigest.isEqual(expectedHash, actualHash)) {
            throw invalidInitData();
        }

        long authDate;
        try {
            authDate = Long.parseLong(fields.getOrDefault("auth_date", ""));
        } catch (NumberFormatException exception) {
            throw invalidInitData();
        }
        Instant authenticatedAt = Instant.ofEpochSecond(authDate);
        Instant now = clock.instant();
        if (authenticatedAt.isBefore(now.minus(maxAge)) || authenticatedAt.isAfter(now.plus(ALLOWED_FUTURE_SKEW))) {
            throw invalidInitData();
        }

        try {
            JsonNode user = objectMapper.readTree(fields.get("user"));
            long telegramUserId = user.path("id").asLong(0);
            if (telegramUserId <= 0) {
                throw invalidInitData();
            }
            return new TelegramUserData(telegramUserId);
        } catch (Exception exception) {
            if (exception instanceof ResponseStatusException responseStatusException) {
                throw responseStatusException;
            }
            throw invalidInitData();
        }
    }

    private Map<String, String> parseFields(String initData) {
        Map<String, String> fields = new TreeMap<>();
        try {
            for (String pair : initData.split("&")) {
                int separator = pair.indexOf('=');
                if (separator <= 0) {
                    throw invalidInitData();
                }
                String key = URLDecoder.decode(pair.substring(0, separator), StandardCharsets.UTF_8);
                String value = URLDecoder.decode(pair.substring(separator + 1), StandardCharsets.UTF_8);
                if (fields.putIfAbsent(key, value) != null) {
                    throw invalidInitData();
                }
            }
        } catch (IllegalArgumentException exception) {
            throw invalidInitData();
        }
        return fields;
    }

    private byte[] telegramSecret(String botToken) {
        return hmac(botToken.getBytes(StandardCharsets.UTF_8), "WebAppData".getBytes(StandardCharsets.UTF_8));
    }

    private byte[] hmac(byte[] key, String data) {
        return hmac(key, data.getBytes(StandardCharsets.UTF_8));
    }

    private byte[] hmac(byte[] key, byte[] data) {
        try {
            Mac mac = Mac.getInstance(HMAC_SHA256);
            mac.init(new SecretKeySpec(key, HMAC_SHA256));
            return mac.doFinal(data);
        } catch (Exception exception) {
            throw new IllegalStateException("Unable to verify Telegram initData", exception);
        }
    }

    private ResponseStatusException invalidInitData() {
        return new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid or expired Telegram initData");
    }
}
