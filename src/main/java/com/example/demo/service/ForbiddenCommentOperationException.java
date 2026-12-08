package com.example.demo.service;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Raised when a user attempts a comment operation reserved for its author,
 * such as deleting someone else's comment.
 */
@ResponseStatus(HttpStatus.FORBIDDEN)
public class ForbiddenCommentOperationException extends RuntimeException {

    /**
     * Creates the exception for the disallowed operation.
     *
     * @param commentId the comment the user is not allowed to modify
     */
    public ForbiddenCommentOperationException(Long commentId) {
        super("Only the author can delete comment " + commentId);
    }
}
