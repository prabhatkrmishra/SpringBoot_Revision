package com.example.demo.dto;

import com.example.demo.entity.Profile;
import com.example.demo.entity.User;

/**
 * JSON representation of one user and the profile fields clients need.
 *
 * @param id       the user id
 * @param username the login name
 * @param email    the email address
 * @param fullName the profile's full name, or an empty string when absent
 * @param bio      the profile's biography, or an empty string when absent
 */
public record UserResponse(Long id, String username, String email, String fullName, String bio) {

    /**
     * Maps a user entity to its response representation.
     *
     * @param user the user to map
     * @return the response with empty profile fields when no profile is attached
     */
    public static UserResponse from(User user) {
        Profile profile = user.getProfile();

        String fullName = profile == null ? "" : profile.getFullName();
        String bio = profile == null ? "" : profile.getBio();

        return new UserResponse(user.getId(), user.getUsername(), user.getEmail(), fullName, bio);
    }
}
