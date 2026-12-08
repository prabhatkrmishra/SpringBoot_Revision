package com.example.demo.entity;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import java.util.ArrayList;
import java.util.List;

/**
 * Application user. It owns a one-to-one profile and a one-to-many collection of posts.
 *
 * <p>The identifier and creation timestamp are inherited from {@link BaseEntity}.</p>
 */
@Entity
@Table(name = "users")
public class User extends BaseEntity {

    @Column(nullable = false, unique = true, length = 50)
    private String username;

    @Column(nullable = false, unique = true, length = 120)
    private String email;

    @Column(nullable = false)
    private String password;

    @OneToOne(cascade = CascadeType.ALL, orphanRemoval = true, fetch = FetchType.LAZY)
    @JoinColumn(name = "profile_id", nullable = false, unique = true)
    private Profile profile;

    @OneToMany(mappedBy = "author", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<Post> posts = new ArrayList<>();

    /**
     * Creates an empty user for JPA.
     */
    public User() {
    }

    /**
     * Adds a post and keeps both sides of the one-to-many relationship in sync.
     *
     * @param post the post to add
     */
    public void addPost(Post post) {
        posts.add(post);
        post.setAuthor(this);
    }

    /**
     * Returns the unique login name.
     *
     * @return the username
     */
    public String getUsername() {
        return username;
    }

    /**
     * Sets the unique login name.
     *
     * @param username the username
     */
    public void setUsername(String username) {
        this.username = username;
    }

    /**
     * Returns the unique email address.
     *
     * @return the email address
     */
    public String getEmail() {
        return email;
    }

    /**
     * Sets the unique email address.
     *
     * @param email the email address
     */
    public void setEmail(String email) {
        this.email = email;
    }

    /**
     * Returns the BCrypt password hash.
     *
     * @return the password hash
     */
    public String getPassword() {
        return password;
    }

    /**
     * Sets the BCrypt password hash.
     *
     * @param password the password hash
     */
    public void setPassword(String password) {
        this.password = password;
    }

    /**
     * Returns the user's profile.
     *
     * @return the profile
     */
    public Profile getProfile() {
        return profile;
    }

    /**
     * Sets the user's profile.
     *
     * @param profile the profile
     */
    public void setProfile(Profile profile) {
        this.profile = profile;
    }

    /**
     * Returns the posts authored by this user.
     *
     * @return the authored posts
     */
    public List<Post> getPosts() {
        return posts;
    }

    /**
     * Sets the posts authored by this user.
     *
     * @param posts the authored posts
     */
    public void setPosts(List<Post> posts) {
        this.posts = posts;
    }
}
