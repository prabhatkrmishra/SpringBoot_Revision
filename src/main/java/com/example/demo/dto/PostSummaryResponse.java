package com.example.demo.dto;

import java.time.LocalDateTime;
import java.util.List;

/**
 * JSON representation of a post in the feed.
 *
 * @param id        the post id
 * @param title     the title
 * @param author    the author's username
 * @param createdAt the creation timestamp
 * @param tags      the tag names
 */
public record PostSummaryResponse(Long id, String title, String author, LocalDateTime createdAt, List<String> tags) {
}
