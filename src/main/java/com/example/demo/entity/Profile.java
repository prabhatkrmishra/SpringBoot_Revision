package com.example.demo.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Profile data that belongs to exactly one user.
 */
@Entity
@Table(name = "profiles")
public class Profile {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String fullName;

    @Column(length = 500)
    private String bio;

    /**
     * Creates an empty profile for JPA.
     */
    public Profile() {
    }

    /**
     * Returns the profile identifier.
     *
     * @return the profile id
     */
    public Long getId() {
        return id;
    }

    /**
     * Sets the profile identifier.
     *
     * @param id the profile id
     */
    public void setId(Long id) {
        this.id = id;
    }

    /**
     * Returns the user's full name.
     *
     * @return the full name
     */
    public String getFullName() {
        return fullName;
    }

    /**
     * Sets the user's full name.
     *
     * @param fullName the full name
     */
    public void setFullName(String fullName) {
        this.fullName = fullName;
    }

    /**
     * Returns the short biography.
     *
     * @return the biography
     */
    public String getBio() {
        return bio;
    }

    /**
     * Sets the short biography.
     *
     * @param bio the biography
     */
    public void setBio(String bio) {
        this.bio = bio;
    }
}
