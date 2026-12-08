package com.example.demo.service;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.ResponseStatus;

/**
 * Raised when a request references a post that does not exist.
 */
@ResponseStatus(HttpStatus.NOT_FOUND)
public class PostNotFoundException extends RuntimeException {

    /**
     * Creates the exception for the missing post.
     *
     * @param postId the requested post id
     */
    public PostNotFoundException(Long postId) {
        super("Post not found: " + postId);
    }
}
