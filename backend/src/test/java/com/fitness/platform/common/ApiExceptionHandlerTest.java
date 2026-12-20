package com.fitness.platform.common;

import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.core.MethodParameter;
import jakarta.validation.Valid;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

class ApiExceptionHandlerTest {
    private final ApiExceptionHandler handler = new ApiExceptionHandler();

    @Test
    void mapsDataIntegrityFailuresToConflict() {
        var problem = handler.handleDataIntegrityViolation(new DataIntegrityViolationException("private db detail"));

        assertEquals(HttpStatus.CONFLICT.value(), problem.getStatus());
        assertFalse(problem.getDetail().contains("private db detail"));
    }

    @Test
    void hidesDetailsFromUnexpectedErrors() {
        var problem = handler.handleUnexpectedError(new IllegalStateException("private implementation detail"));

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR.value(), problem.getStatus());
        assertFalse(problem.getDetail().contains("private implementation detail"));
    }

    @Test
    void includesInvalidFieldNamesInBadRequestResponse() throws NoSuchMethodException {
        BeanPropertyBindingResult bindingResult = new BeanPropertyBindingResult(new Object(), "request");
        bindingResult.addError(new FieldError("request", "title", null, false, null, null, "must not be blank"));
        MethodParameter parameter = new MethodParameter(
                getClass().getDeclaredMethod("validatedRequest", Object.class), 0
        );

        var problem = handler.handleInvalidArguments(new MethodArgumentNotValidException(parameter, bindingResult));

        assertEquals(HttpStatus.BAD_REQUEST.value(), problem.getStatus());
        assertEquals("must not be blank", ((java.util.Map<?, ?>) problem.getProperties().get("errors")).get("title"));
    }

    private void validatedRequest(@Valid Object request) {
    }
}