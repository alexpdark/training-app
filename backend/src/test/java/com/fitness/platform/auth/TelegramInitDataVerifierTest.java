package com.fitness.platform.auth;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.HexFormat;
import java.util.Map;
import java.util.TreeMap;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TelegramInitDataVerifierTest {
    private static final String BOT_TOKEN = "123456:example-token";
    private static final Instant NOW = Instant.parse("2026-12-04T18:00:00Z");
    private TelegramInitDataVerifier verifier;

    @BeforeEach
    void setUp() {
        verifier = new TelegramInitDataVerifier(
                new ObjectMapper(), Duration.ofMinutes(5), Clock.fixed(NOW, ZoneOffset.UTC)
        );
    }

    @Test
    void acceptsValidInitDataAndReturnsTelegramUserId() {
        TelegramUserData user = verifier.verify(signedInitData(NOW.getEpochSecond()), BOT_TOKEN);

        assertEquals(42L, user.id());
    }

    @Test
    void rejectsTamperedInitData() {
        String initData = signedInitData(NOW.getEpochSecond()).replace("42%2C%22first_name", "43%2C%22first_name");

        assertThrows(ResponseStatusException.class, () -> verifier.verify(initData, BOT_TOKEN));
    }

    @Test
    void rejectsExpiredInitData() {
        String initData = signedInitData(NOW.minus(Duration.ofMinutes(6)).getEpochSecond());

        assertThrows(ResponseStatusException.class, () -> verifier.verify(initData, BOT_TOKEN));
    }

    @Test
    void rejectsDuplicateParameters() {
        String initData = signedInitData(NOW.getEpochSecond()) + "&auth_date=" + NOW.getEpochSecond();

        assertThrows(ResponseStatusException.class, () -> verifier.verify(initData, BOT_TOKEN));
    }

    private String signedInitData(long authDate) {
        try {
            Map<String, String> fields = new TreeMap<>();
            fields.put("auth_date", Long.toString(authDate));
            fields.put("query_id", "AAE-test");
            fields.put("user", "{\"id\":42,\"first_name\":\"Test\"}");
            String checkString = fields.entrySet().stream()
                    .map(entry -> entry.getKey() + "=" + entry.getValue())
                    .collect(java.util.stream.Collectors.joining("\n"));
            byte[] secret = hmac(BOT_TOKEN.getBytes(StandardCharsets.UTF_8), "WebAppData".getBytes(StandardCharsets.UTF_8));
            String hash = HexFormat.of().formatHex(hmac(secret, checkString.getBytes(StandardCharsets.UTF_8)));
            fields.put("hash", hash);
            return fields.entrySet().stream()
                    .map(entry -> encode(entry.getKey()) + "=" + encode(entry.getValue()))
                    .collect(java.util.stream.Collectors.joining("&"));
        } catch (Exception exception) {
            throw new IllegalStateException(exception);
        }
    }

    private String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    private byte[] hmac(byte[] key, byte[] value) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(key, "HmacSHA256"));
        return mac.doFinal(value);
    }
}
