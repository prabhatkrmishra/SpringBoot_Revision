package com.example.demo.service;

/**
 * Raised when a registration uses an existing username or email.
 */
public class DuplicateUserException extends RuntimeException {

    private final String field;

    /**
     * Creates the exception for the conflicting request field.
     *
     * @param field   the field name, either username or email
     * @param message the user-facing message
     */
    public DuplicateUserException(String field, String message) {
        super(message);
        this.field = field;
    }

    /**
     * Returns the request field that caused the conflict.
     *
     * @return the field name
     */
    public String getField() {
        return field;
    }
}
