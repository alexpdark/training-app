package com.fitness.platform.common;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;
import com.fitness.platform.payment.TelegramBotApiException;

@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(ResponseStatusException.class)
    ProblemDetail handleResponseStatus(ResponseStatusException exception) {
        return ProblemDetail.forStatusAndDetail(
                exception.getStatusCode(),
                exception.getReason() == null ? "Request could not be completed" : exception.getReason()
        );
    }

    @ExceptionHandler(ServiceNotConfiguredException.class)
    ProblemDetail handleConfigurationError(ServiceNotConfiguredException exception) {
        return ProblemDetail.forStatusAndDetail(
                HttpStatus.SERVICE_UNAVAILABLE,
                "The requested service is not configured"
        );
    }

    @ExceptionHandler(TelegramBotApiException.class)
    ProblemDetail handleTelegramApiError(TelegramBotApiException exception) {
        return ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_GATEWAY,
                "Telegram Bot API could not complete the requested operation"
        );
    }
}
