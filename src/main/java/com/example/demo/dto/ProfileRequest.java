package com.example.demo.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * JSON request body for updating the current user's profile.
 */
public class ProfileRequest {

    @NotBlank(message = "Full name is required.")
    @Size(max = 100, message = "Full name must be at most 100 characters.")
    private String fullName;

    @Size(max = 500, message = "Bio must be at most 500 characters.")
    private String bio;

    /**
     * Creates an empty request for Jackson.
     */
    public ProfileRequest() {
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
     * @return the bio
     */
    public String getBio() {
        return bio;
    }

    /**
     * Sets the short biography.
     *
     * @param bio the bio
     */
    public void setBio(String bio) {
        this.bio = bio;
    }
}
