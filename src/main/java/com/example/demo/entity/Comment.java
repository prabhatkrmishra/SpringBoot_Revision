package com.example.demo.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Comment written by a user on a post.
 *
 * <p>The identifier and creation timestamp are inherited from {@link BaseEntity}.</p>
 */
@Entity
@Table(name = "comments")
public class Comment extends BaseEntity {

    @Column(nullable = false, length = 1000)
    private String content;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "post_id", nullable = false)
    private Post post;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "author_id", nullable = false)
    private User author;

    /**
     * Creates an empty comment for JPA.
     */
    public Comment() {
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

    /**
     * Returns the post this comment belongs to.
     *
     * @return the post
     */
    public Post getPost() {
        return post;
    }

    /**
     * Sets the post this comment belongs to.
     *
     * @param post the post
     */
    public void setPost(Post post) {
        this.post = post;
    }

    /**
     * Returns the comment author.
     *
     * @return the author
     */
    public User getAuthor() {
        return author;
    }

    /**
     * Sets the comment author.
     *
     * @param author the author
     */
    public void setAuthor(User author) {
        this.author = author;
    }
}
