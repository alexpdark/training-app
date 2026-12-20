package com.fitness.platform.payment;

import com.fitness.platform.common.ServiceNotConfiguredException;
import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.List;
import java.util.Map;

@Component
public class TelegramBotClient {
    private final RestClient restClient;
    private final String botToken;

    public TelegramBotClient(RestClient.Builder builder,
                             @Value("${app.telegram.bot-token}") String botToken) {
        this.botToken = botToken;
        this.restClient = builder.baseUrl("https://api.telegram.org").build();
    }

    public String createInvoiceLink(String title, String description, String payload, int amountStars) {
        JsonNode result = call("createInvoiceLink", Map.of(
                "title", title,
                "description", description,
                "payload", payload,
                "provider_token", "",
                "currency", "XTR",
                "prices", List.of(Map.of("label", title, "amount", amountStars))
        ));
        if (!result.isTextual() || result.asText().isBlank()) {
            throw new TelegramBotApiException("Telegram Bot API returned an invalid invoice link");
        }
        return result.asText();
    }

    public void answerPreCheckout(String queryId, boolean approved, String errorMessage) {
        Map<String, Object> request = approved
                ? Map.of("pre_checkout_query_id", queryId, "ok", true)
                : Map.of("pre_checkout_query_id", queryId, "ok", false, "error_message", errorMessage);
        call("answerPreCheckoutQuery", request);
    }

    public void refundStarPayment(long telegramUserId, String chargeId) {
        JsonNode result = call("refundStarPayment", Map.of(
                "user_id", telegramUserId,
                "telegram_payment_charge_id", chargeId
        ));
        if (!result.asBoolean(false)) {
            throw new TelegramBotApiException("Telegram Bot API did not confirm the Stars refund");
        }
    }

    public void sendMessage(long telegramUserId, String text) {
        call("sendMessage", Map.of("chat_id", telegramUserId, "text", text));
    }

    private JsonNode call(String method, Map<String, ?> body) {
        if (botToken == null || botToken.isBlank()) {
            throw new ServiceNotConfiguredException("Telegram Bot API is not configured");
        }
        try {
            JsonNode response = restClient.post()
                    .uri("/bot{token}/{method}", botToken, method)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(JsonNode.class);
            if (response == null || !response.path("ok").asBoolean(false)) {
                throw new TelegramBotApiException("Telegram Bot API rejected " + method);
            }
            return response.path("result");
        } catch (RestClientException exception) {
            throw new TelegramBotApiException("Telegram Bot API request failed for " + method, exception);
        }
    }
}
