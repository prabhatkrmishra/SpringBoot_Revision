package com.example.demo.controller;

import com.example.demo.dto.RegisterRequest;
import com.example.demo.entity.Post;
import com.example.demo.repository.PostRepository;
import com.example.demo.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.hamcrest.Matchers.hasItem;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Verifies the JSON API, its Basic authentication, and its status codes.
 *
 * <p>The test transaction rolls back every write, so the seeded demo data is
 * restored after each test.</p>
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class PostApiTest {

    private static final String DEMO = "demo";
    private static final String DEMO_PASSWORD = "password";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PostRepository postRepository;

    @Autowired
    private UserService userService;

    /**
     * Verifies that the API rejects anonymous requests with 401.
     *
     * @throws Exception when MockMvc cannot perform the request
     */
    @Test
    void anonymousRequestIsUnauthorized() throws Exception {
        mockMvc.perform(get("/api/posts"))
                .andExpect(status().isUnauthorized());
    }

    /**
     * Verifies that the feed returns JSON summaries with author and tags.
     *
     * @throws Exception when MockMvc cannot perform the request
     */
    @Test
    void listReturnsJsonFeed() throws Exception {
        mockMvc.perform(get("/api/posts").with(httpBasic(DEMO, DEMO_PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").exists())
                .andExpect(jsonPath("$[0].title").exists())
                .andExpect(jsonPath("$[0].author").value(DEMO))
                .andExpect(jsonPath("$[0].tags").isArray());
    }

    /**
     * Verifies the optional tag filter.
     *
     * @throws Exception when MockMvc cannot perform the request
     */
    @Test
    void listFiltersByTag() throws Exception {
        mockMvc.perform(get("/api/posts")
                        .param("tag", "spring")
                        .with(httpBasic(DEMO, DEMO_PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].tags", hasItem("spring")));
    }

    /**
     * Verifies that the detail response contains content and comments.
     *
     * @throws Exception when MockMvc cannot perform the request
     */
    @Test
    void detailReturnsContentAndComments() throws Exception {
        Post post = seededPost();

        mockMvc.perform(get("/api/posts/" + post.getId()).with(httpBasic(DEMO, DEMO_PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content").exists())
                .andExpect(jsonPath("$.comments").isArray());
    }

    /**
     * Verifies that a missing post returns 404.
     *
     * @throws Exception when MockMvc cannot perform the request
     */
    @Test
    void missingPostReturnsNotFound() throws Exception {
        mockMvc.perform(get("/api/posts/999999").with(httpBasic(DEMO, DEMO_PASSWORD)))
                .andExpect(status().isNotFound());
    }

    /**
     * Verifies creation, the 201 status, and the Location header.
     *
     * @throws Exception when MockMvc cannot perform the request
     */
    @Test
    void createReturnsCreatedAndLocation() throws Exception {
        mockMvc.perform(post("/api/posts")
                        .with(httpBasic(DEMO, DEMO_PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"API post","content":"Created over HTTP","tags":"api, rest"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.title").value("API post"))
                .andExpect(jsonPath("$.tags", hasItem("api")));
    }

    /**
     * Verifies that bean validation failures return 400 with field messages.
     *
     * @throws Exception when MockMvc cannot perform the request
     */
    @Test
    void invalidBodyReturnsFieldErrors() throws Exception {
        mockMvc.perform(post("/api/posts")
                        .with(httpBasic(DEMO, DEMO_PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"","content":"Body"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.title").value("Title is required."));
    }

    /**
     * Verifies that an overlong individual tag is a 400, not a server error.
     *
     * @throws Exception when MockMvc cannot perform the request
     */
    @Test
    void overlongTagReturnsFieldError() throws Exception {
        mockMvc.perform(post("/api/posts")
                        .with(httpBasic(DEMO, DEMO_PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Tag test","content":"Body","tags":"%s"}
                                """.formatted("a".repeat(51))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.tags").exists());
    }

    /**
     * Verifies that the author can replace a post.
     *
     * @throws Exception when MockMvc cannot perform the request
     */
    @Test
    void authorCanReplacePost() throws Exception {
        Post post = seededPost();

        mockMvc.perform(put("/api/posts/" + post.getId())
                        .with(httpBasic(DEMO, DEMO_PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Updated via API","content":"New body","tags":"rest"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.title").value("Updated via API"))
                .andExpect(jsonPath("$.tags", hasItem("rest")));
    }

    /**
     * Verifies that another authenticated user cannot replace a post.
     *
     * @throws Exception when MockMvc cannot perform the request
     */
    @Test
    void nonAuthorCannotReplacePost() throws Exception {
        registerOtherUser();
        Post post = seededPost();

        mockMvc.perform(put("/api/posts/" + post.getId())
                        .with(httpBasic("other", DEMO_PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"Hijacked","content":"Body","tags":""}
                                """))
                .andExpect(status().isForbidden());
    }

    /**
     * Verifies that deleting a post returns 204 and removes it.
     *
     * @throws Exception when MockMvc cannot perform the request
     */
    @Test
    void authorCanDeletePost() throws Exception {
        Post post = seededPost();

        mockMvc.perform(delete("/api/posts/" + post.getId())
                        .with(httpBasic(DEMO, DEMO_PASSWORD)))
                .andExpect(status().isNoContent());

        mockMvc.perform(get("/api/posts/" + post.getId()).with(httpBasic(DEMO, DEMO_PASSWORD)))
                .andExpect(status().isNotFound());
    }

    /**
     * Returns the seeded post used by most tests.
     *
     * @return the seeded post
     */
    private Post seededPost() {
        return postRepository.findAllWithAuthorAndTags().stream()
                .filter(post -> post.getTitle().equals("Getting started with Spring Boot"))
                .findFirst()
                .orElseThrow();
    }

    /**
     * Registers a second user so ownership checks can be exercised.
     */
    private void registerOtherUser() {
        RegisterRequest request = new RegisterRequest();
        request.setUsername("other");
        request.setEmail("other@example.com");
        request.setFullName("Other User");
        request.setPassword(DEMO_PASSWORD);
        userService.register(request);
    }
}
