package com.example.demo.service;

import com.example.demo.dto.ProfileRequest;
import com.example.demo.dto.RegisterRequest;
import com.example.demo.entity.User;

/**
 * Contract for registration and profile operations.
 *
 * <p>Controllers depend on this interface rather than on
 * {@link UserServiceImpl}, so the web layer stays independent of the
 * persistence implementation and tests can substitute a stub.</p>
 */
public interface UserService {

    /**
     * Registers a user and creates the matching one-to-one profile.
     *
     * @param request the validated registration body
     * @return the saved user
     * @throws DuplicateUserException when the username or email is already taken
     */
    User register(RegisterRequest request);

    /**
     * Loads a user by login name together with the profile.
     *
     * @param username the login name
     * @return the user
     * @throws IllegalStateException when the user does not exist
     */
    User getByUsername(String username);

    /**
     * Updates the current user's profile.
     *
     * @param username the login name
     * @param request  the validated profile body
     * @return the saved user
     */
    User updateProfile(String username, ProfileRequest request);
}
