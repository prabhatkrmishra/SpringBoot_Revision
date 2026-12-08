package com.example.demo.controller.api;

import com.example.demo.service.DuplicateUserException;
import com.example.demo.service.InvalidTagException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Converts validation and conflict failures from the JSON API into field-to-message objects.
 */
@RestControllerAdvice
public class ApiExceptionHandler {

    /**
     * Returns 400 with one message per invalid field.
     *
     * @param exception the validation failure
     * @return field name to validation message
     */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, String> handleValidation(MethodArgumentNotValidException exception) {
        Map<String, String> errors = new LinkedHashMap<>();
        for (FieldError error : exception.getBindingResult().getFieldErrors()) {
            errors.putIfAbsent(error.getField(), error.getDefaultMessage());
        }
        return errors;
    }

    /**
     * Returns 400 when a single tag exceeds the database column length.
     *
     * @param exception the rejected tag
     * @return the tag field error
     */
    @ExceptionHandler(InvalidTagException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, String> handleInvalidTag(InvalidTagException exception) {
        return Map.of("tags", exception.getMessage());
    }

    /**
     * Returns 409 when registration reuses a username or email.
     *
     * @param exception the conflict
     * @return the conflicting field and its message
     */
    @ExceptionHandler(DuplicateUserException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public Map<String, String> handleDuplicateUser(DuplicateUserException exception) {
        return Map.of(exception.getField(), exception.getMessage());
    }

    /**
     * Returns 409 when a concurrent registration wins the unique constraint race.
     *
     * @return a generic conflict message
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public Map<String, String> handleDataIntegrityViolation() {
        return Map.of("error", "Username or email is already taken.");
    }
}
