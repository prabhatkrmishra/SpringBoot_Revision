package com.example.demo.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Central Spring Security configuration for the JSON API and its static frontend.
 *
 * <p>The API is stateless and uses HTTP Basic credentials on every request.
 * No session or cookie is created, so CSRF protection (which guards
 * cookie-based sessions) is disabled. Static files and registration are public;
 * every other request must be authenticated.</p>
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    /**
     * Provides BCrypt password hashing for registration and authentication.
     *
     * <p>The same encoder bean is injected into the user service to hash new
     * passwords and used by Spring Security's authentication provider to compare
     * the submitted password with the stored hash.</p>
     *
     * @return the password encoder
     */
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    /**
     * Secures the API with stateless HTTP Basic authentication.
     *
     * <p>The static frontend and the registration endpoint are public. All other
     * requests, including reads, need valid credentials. Because clients send
     * credentials explicitly and the server never creates a session, there is no
     * CSRF token to validate.</p>
     *
     * @param http the security builder supplied by Spring Security
     * @return the security filter chain
     * @throws Exception when the filter chain cannot be built
     */
    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers(
                                "/",
                                "/index.html",
                                "/favicon.ico",
                                "/css/**",
                                "/js/**",
                                "/error"
                        ).permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/auth/register").permitAll()
                        .anyRequest().authenticated()
                )
                .httpBasic(Customizer.withDefaults())
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .csrf(AbstractHttpConfigurer::disable);

        return http.build();
    }
}
