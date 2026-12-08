package com.example.demo.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * JSON request body for adding a comment.
 */
public class CommentRequest {

    @NotBlank(message = "Comment is required.")
    @Size(max = 1000, message = "Comment must be at most 1000 characters.")
    private String content;

    /**
     * Creates an empty request for Jackson.
     */
    public CommentRequest() {
    }

    /**
     * Returns the comment text.
     *
     * @return the content
     */
    public String getContent() {
        return content;
    }

    /**
     * Sets the comment text.
     *
     * @param content the content
     */
    public void setContent(String content) {
        this.content = content;
    }
}
