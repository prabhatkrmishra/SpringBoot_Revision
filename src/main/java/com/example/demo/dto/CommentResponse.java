package com.example.demo.dto;

import com.example.demo.entity.Comment;

import java.time.LocalDateTime;

/**
 * JSON representation of a comment.
 *
 * @param id        the comment id
 * @param content   the comment text
 * @param author    the author's username
 * @param createdAt the creation timestamp
 */
public record CommentResponse(Long id, String content, String author, LocalDateTime createdAt) {

    /**
     * Builds the response payload from a persisted comment.
     *
     * @param comment the comment entity, with its author loaded
     * @return the matching response
     */
    public static CommentResponse from(Comment comment) {
        return new CommentResponse(
                comment.getId(),
                comment.getContent(),
                comment.getAuthor().getUsername(),
                comment.getCreatedAt());
    }
}
