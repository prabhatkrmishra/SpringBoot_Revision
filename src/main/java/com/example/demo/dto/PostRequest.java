package com.example.demo.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * JSON request body for creating or replacing a post.
 */
public class PostRequest {

    @NotBlank(message = "Title is required.")
    @Size(max = 150, message = "Title must be at most 150 characters.")
    private String title;

    @NotBlank(message = "Content is required.")
    @Size(max = 10000, message = "Content must be at most 10000 characters.")
    private String content;

    @Size(max = 200, message = "Tags must be at most 200 characters.")
    private String tags;

    /**
     * Creates an empty request for Jackson.
     */
    public PostRequest() {
    }

    /**
     * Returns the post title.
     *
     * @return the title
     */
    public String getTitle() {
        return title;
    }

    /**
     * Sets the post title.
     *
     * @param title the title
     */
    public void setTitle(String title) {
        this.title = title;
    }

    /**
     * Returns the post body.
     *
     * @return the content
     */
    public String getContent() {
        return content;
    }

    /**
     * Sets the post body.
     *
     * @param content the content
     */
    public void setContent(String content) {
        this.content = content;
    }

    /**
     * Returns the comma-separated tag names.
     *
     * @return the tags input
     */
    public String getTags() {
        return tags;
    }

    /**
     * Sets the comma-separated tag names.
     *
     * @param tags the tags input
     */
    public void setTags(String tags) {
        this.tags = tags;
    }
}
