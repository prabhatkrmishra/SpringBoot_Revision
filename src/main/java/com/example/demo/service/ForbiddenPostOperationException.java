package com.example.demo.service;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Raised when an authenticated user tries to change a post they did not write.
 */
@ResponseStatus(HttpStatus.FORBIDDEN)
public class ForbiddenPostOperationException extends RuntimeException {

    /**
     * Creates the exception for the rejected operation.
     *
     * @param postId the post id
     */
    public ForbiddenPostOperationException(Long postId) {
        super("Only the author can modify post " + postId);
    }
}
