package com.example.demo.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.Table;

import java.util.LinkedHashSet;
import java.util.Set;

/**
 * Tag that can belong to many posts.
 */
@Entity
@Table(name = "tags")
public class Tag {

    /**
     * Maximum tag name length. It matches the database column and the service-level validation.
     */
    public static final int MAX_NAME_LENGTH = 50;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = MAX_NAME_LENGTH)
    private String name;

    @ManyToMany(mappedBy = "tags", fetch = FetchType.LAZY)
    private Set<Post> posts = new LinkedHashSet<>();

    /**
     * Creates an empty tag for JPA.
     */
    public Tag() {
    }

    /**
     * Returns the tag identifier.
     *
     * @return the tag id
     */
    public Long getId() {
        return id;
    }

    /**
     * Sets the tag identifier.
     *
     * @param id the tag id
     */
    public void setId(Long id) {
        this.id = id;
    }

    /**
     * Returns the tag name.
     *
     * @return the tag name
     */
    public String getName() {
        return name;
    }

    /**
     * Sets the tag name.
     *
     * @param name the tag name
     */
    public void setName(String name) {
        this.name = name;
    }

    /**
     * Returns the posts that use this tag.
     *
     * @return the posts
     */
    public Set<Post> getPosts() {
        return posts;
    }

    /**
     * Sets the posts that use this tag.
     *
     * @param posts the posts
     */
    public void setPosts(Set<Post> posts) {
        this.posts = posts;
    }
}
