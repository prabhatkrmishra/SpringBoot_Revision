package com.example.demo.controller;

import com.example.demo.dto.RegisterRequest;
import com.example.demo.dto.UserResponse;
import com.example.demo.service.DuplicateUserException;
import com.example.demo.service.UserService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * JSON API for registration and the authenticated user's account.
 *
 * <p>The class returns response records that Jackson serializes to JSON, so
 * entities and their lazy associations never leak into the response body.</p>
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserService userService;

    /**
     * Creates the controller with constructor injection.
     *
     * @param userService service used to register users and read the current account
     */
    public AuthController(UserService userService) {
        this.userService = userService;
    }

    /**
     * Registers a new account and creates the matching profile.
     *
     * @param request the validated registration body
     * @return 201 with the created user
     * @throws DuplicateUserException when the username or email is already taken
     */
    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse register(@Valid @RequestBody RegisterRequest request) {
        return UserResponse.from(userService.register(request));
    }

    /**
     * Returns the account of the authenticated user.
     *
     * @param authentication the current principal
     * @return the authenticated user
     */
    @GetMapping("/me")
    public UserResponse me(Authentication authentication) {
        return UserResponse.from(userService.getByUsername(authentication.getName()));
    }
}
