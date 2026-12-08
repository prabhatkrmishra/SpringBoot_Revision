package com.example.demo.controller;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Verifies registration, the current-user endpoint, and profile updates.
 */
@Transactional
class AuthApiTest extends ApiTestSupport {

    /**
     * Verifies that the static frontend is public and the API is not.
     *
     * @throws Exception when MockMvc cannot perform the request
     */
    @Test
    void staticFrontendIsPublicAndApiIsProtected() throws Exception {
        mockMvc.perform(get("/index.html"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.TEXT_HTML));

        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());
    }

    /**
     * Verifies that registration returns 201 with the public user view.
     *
     * @throws Exception when MockMvc cannot perform the request
     */
    @Test
    void registerReturnsCreatedUser() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"newuser","email":"new@example.com",
                                 "fullName":"New User","password":"secret123"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.username").value("newuser"))
                .andExpect(jsonPath("$.fullName").value("New User"));
    }

    /**
     * Verifies that a duplicate username returns 409 with the field name.
     *
     * @throws Exception when MockMvc cannot perform the request
     */
    @Test
    void duplicateRegistrationReturnsConflict() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"demo","email":"other-demo@example.com",
                                 "fullName":"Duplicate","password":"secret123"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.username").value("Username is already taken."));
    }

    /**
     * Verifies that bean validation failures return 400 with field messages.
     *
     * @throws Exception when MockMvc cannot perform the request
     */
    @Test
    void invalidRegistrationReturnsFieldErrors() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"username":"","email":"not-an-email",
                                 "fullName":"","password":"short"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.username").exists())
                .andExpect(jsonPath("$.email").exists());
    }

    /**
     * Verifies that Basic credentials resolve the current user.
     *
     * @throws Exception when MockMvc cannot perform the request
     */
    @Test
    void meReturnsCurrentUser() throws Exception {
        mockMvc.perform(get("/api/auth/me").with(httpBasic(DEMO, DEMO_PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(DEMO))
                .andExpect(jsonPath("$.fullName").value("Demo User"));
    }

    /**
     * Verifies that the profile can be read and replaced.
     *
     * @throws Exception when MockMvc cannot perform the request
     */
    @Test
    void profileCanBeReadAndUpdated() throws Exception {
        mockMvc.perform(get("/api/profile").with(httpBasic(DEMO, DEMO_PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Demo User"));

        mockMvc.perform(put("/api/profile")
                        .with(httpBasic(DEMO, DEMO_PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"fullName":"Demo Updated","bio":"Fresh bio"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("Demo Updated"))
                .andExpect(jsonPath("$.bio").value("Fresh bio"));
    }
}
