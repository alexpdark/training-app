package com.fitness.platform.payment;

import com.fitness.platform.common.ServiceNotConfiguredException;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

@RestController
@RequestMapping("/api/v1/telegram")
public class TelegramWebhookController {
    private static final String SECRET_HEADER = "X-Telegram-Bot-Api-Secret-Token";
    private final String webhookSecret;
    private final PaymentService paymentService;
    private final TelegramBotClient telegramBotClient;

    public TelegramWebhookController(
            @Value("${app.telegram.webhook-secret:}") String webhookSecret,
            PaymentService paymentService,
            TelegramBotClient telegramBotClient
    ) {
        this.webhookSecret = webhookSecret;
        this.paymentService = paymentService;
        this.telegramBotClient = telegramBotClient;
    }

    @PostMapping("/webhook")
    public ResponseEntity<WebhookResponse> handleUpdate(
            @RequestHeader(value = SECRET_HEADER, required = false) String providedSecret,
            @RequestBody JsonNode update
    ) {
        verifySecret(providedSecret);
        JsonNode preCheckout = update.path("pre_checkout_query");
        if (!preCheckout.isMissingNode()) {
            handlePreCheckout(preCheckout);
            return ResponseEntity.ok(new WebhookResponse(true));
        }

        JsonNode message = update.path("message");
        JsonNode successfulPayment = message.path("successful_payment");
        if (!successfulPayment.isMissingNode()) {
            handleSuccessfulPayment(message.path("from").path("id").asLong(0), successfulPayment);
            return ResponseEntity.ok(new WebhookResponse(true));
        }

        String text = message.path("text").asText("");
        if (text.matches("(?i)^/paysupport(?:@[a-z0-9_]+)?(?:\\s.*)?$")) {
            long telegramUserId = message.path("from").path("id").asLong(0);
            if (telegramUserId <= 0) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Telegram user is missing");
            }
            telegramBotClient.sendMessage(telegramUserId,
                    "По вопросам платежей и возвратов напишите в поддержку: " +
                            "укажите Telegram username и название приобретённой программы.");
        }
        return ResponseEntity.ok(new WebhookResponse(true));
    }

    private void verifySecret(String providedSecret) {
        if (webhookSecret == null || webhookSecret.isBlank()) {
            throw new ServiceNotConfiguredException("Telegram webhook secret is not configured");
        }
        if (providedSecret == null || !MessageDigest.isEqual(
                webhookSecret.getBytes(StandardCharsets.UTF_8),
                providedSecret.getBytes(StandardCharsets.UTF_8)
        )) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid Telegram webhook secret");
        }
    }

    private void handlePreCheckout(JsonNode query) {
        String queryId = query.path("id").asText("");
        JsonNode from = query.path("from");
        String payload = query.path("invoice_payload").asText("");
        PaymentService.PreCheckoutResult result = paymentService.validatePreCheckout(
                payload,
                from.path("id").asLong(0),
                query.path("currency").asText(""),
                query.path("total_amount").asInt(-1)
        );
        telegramBotClient.answerPreCheckout(queryId, result.approved(), result.errorMessage());
    }

    private void handleSuccessfulPayment(long telegramUserId, JsonNode payment) {
        paymentService.processSuccessfulPayment(
                payment.path("invoice_payload").asText(""),
                telegramUserId,
                payment.path("currency").asText(""),
                payment.path("total_amount").asInt(-1),
                payment.path("telegram_payment_charge_id").asText("")
        );
    }

    public record WebhookResponse(boolean ok) {
    }
}
