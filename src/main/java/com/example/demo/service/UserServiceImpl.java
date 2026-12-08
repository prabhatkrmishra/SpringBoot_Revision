package com.example.demo.service;

import com.example.demo.dto.ProfileRequest;
import com.example.demo.dto.RegisterRequest;
import com.example.demo.entity.Profile;
import com.example.demo.entity.User;
import com.example.demo.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Default {@link UserService} implementation backed by JPA repositories.
 *
 * <p>Spring injects this bean wherever a {@link UserService} is requested.
 * Transaction boundaries live here because they are a persistence concern,
 * not part of the service contract.</p>
 */
@Service
public class UserServiceImpl implements UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    /**
     * Creates the service with constructor injection.
     *
     * @param userRepository  repository used to persist users
     * @param passwordEncoder encoder used to hash raw passwords
     */
    public UserServiceImpl(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional
    public User register(RegisterRequest request) {
        String username = request.getUsername().trim();
        String email = request.getEmail().trim();

        if (userRepository.existsByUsername(username)) {
            throw new DuplicateUserException("username", "Username is already taken.");
        }
        if (userRepository.existsByEmail(email)) {
            throw new DuplicateUserException("email", "Email is already registered.");
        }

        Profile profile = new Profile();
        profile.setFullName(request.getFullName().trim());
        profile.setBio("");

        User user = new User();
        user.setUsername(username);
        user.setEmail(email);
        user.setPassword(passwordEncoder.encode(request.getPassword()));
        user.setProfile(profile);

        return userRepository.save(user);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(readOnly = true)
    public User getByUsername(String username) {
        return userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalStateException("User not found: " + username));
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional
    public User updateProfile(String username, ProfileRequest request) {
        User user = getByUsername(username);
        Profile profile = user.getProfile();

        if (profile == null) {
            profile = new Profile();
            user.setProfile(profile);
        }

        profile.setFullName(request.getFullName().trim());
        if (request.getBio() == null) {
            profile.setBio("");
        } else {
            profile.setBio(request.getBio().trim());
        }

        return userRepository.save(user);
    }
}
