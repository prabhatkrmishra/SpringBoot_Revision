package com.example.demo.auth;

import com.example.demo.entity.User;
import com.example.demo.repository.UserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/**
 * Adapter between the application's {@code users} table and Spring Security.
 *
 * <p>During HTTP Basic authentication, Spring Security's authentication provider
 * calls {@link #loadUserByUsername(String)} with the submitted username. The
 * returned {@link UserDetails} carries the BCrypt hash that the provider compares
 * with the raw password from the request's {@code Authorization} header.</p>
 */
@Service
public class CustomUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    /**
     * Creates the service with constructor injection.
     *
     * @param userRepository repository used to find the login record
     */
    public CustomUserDetailsService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    /**
     * Converts the application user into a Spring Security principal.
     *
     * @param username the submitted login name
     * @return the security principal with the ROLE_USER authority
     * @throws UsernameNotFoundException when no matching user exists
     */
    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + username));

        // The entity and Spring Security's User both use the simple name "User".
        // The fully qualified name keeps the security principal explicit here.
        // "roles" prepends ROLE_, so this account receives the ROLE_USER authority.
        return org.springframework.security.core.userdetails.User.withUsername(user.getUsername())
                .password(user.getPassword())
                .roles("USER")
                .build();
    }
}
