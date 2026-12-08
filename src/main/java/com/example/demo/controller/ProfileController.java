package com.example.demo.controller;

import com.example.demo.dto.ProfileRequest;
import com.example.demo.dto.UserResponse;
import com.example.demo.service.UserService;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * JSON API for the authenticated user's profile.
 *
 * <p>Every endpoint identifies the user through the current
 * {@link Authentication} and returns a {@link UserResponse}, never the
 * entity itself.</p>
 */
@RestController
@RequestMapping("/api/profile")
public class ProfileController {

    private final UserService userService;

    /**
     * Creates the controller with constructor injection.
     *
     * @param userService service used to read and update users
     */
    public ProfileController(UserService userService) {
        this.userService = userService;
    }

    /**
     * Returns the profile of the authenticated user.
     *
     * @param authentication the current principal
     * @return the current user
     */
    @GetMapping
    public UserResponse getProfile(Authentication authentication) {
        return UserResponse.from(userService.getByUsername(authentication.getName()));
    }

    /**
     * Replaces the full name and bio of the authenticated user's profile.
     *
     * @param request        the validated profile body
     * @param authentication the current principal
     * @return the updated user
     */
    @PutMapping
    public UserResponse update(@Valid @RequestBody ProfileRequest request, Authentication authentication) {
        return UserResponse.from(userService.updateProfile(authentication.getName(), request));
    }
}
