package com.example.demo.service;

/**
 * Raised when a tag name is longer than the database column allows.
 */
public class InvalidTagException extends RuntimeException {

    /**
     * Creates the exception with a user-facing validation message.
     *
     * @param message the validation message
     */
    public InvalidTagException(String message) {
        super(message);
    }
}
