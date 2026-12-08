package com.example.demo.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * JSON representation of one post with its content and comments.
 *
 * @param id        the post id
 * @param title     the title
 * @param content   the body
 * @param author    the author's username
 * @param createdAt the creation timestamp
 * @param tags      the tag names
 * @param comments  the comments in creation order
 */
public record PostResponse(
        Long id,
        String title,
        String content,
        String author,
        LocalDateTime createdAt,
        List<String> tags,
        List<CommentResponse> comments) {
}
