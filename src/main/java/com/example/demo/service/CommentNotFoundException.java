package com.example.demo.service;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Raised when a request references a comment that does not exist, or that does
 * not belong to the post in the request path.
 */
@ResponseStatus(HttpStatus.NOT_FOUND)
public class CommentNotFoundException extends RuntimeException {

    /**
     * Creates the exception for the missing comment.
     *
     * @param commentId the requested comment id
     */
    public CommentNotFoundException(Long commentId) {
        super("Comment not found: " + commentId);
    }
}
