package com.example.demo.controller;

import com.example.demo.entity.Comment;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.httpBasic;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Verifies comment creation, deletion, ownership, and missing-post handling.
 */
@Transactional
class CommentApiTest extends ApiTestSupport {

    @Autowired
    private EntityManager entityManager;

    /**
     * Verifies that a comment is created with 201 and a Location header.
     *
     * @throws Exception when MockMvc cannot perform the request
     */
    @Test
    void addCommentReturnsCreated() throws Exception {
        mockMvc.perform(post("/api/posts/" + seededPost().getId() + "/comments")
                        .with(httpBasic(DEMO, DEMO_PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"content":"A REST comment"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().exists("Location"))
                .andExpect(jsonPath("$.content").value("A REST comment"))
                .andExpect(jsonPath("$.author").value(DEMO));
    }

    /**
     * Verifies that commenting on a missing post returns 404.
     *
     * @throws Exception when MockMvc cannot perform the request
     */
    @Test
    void commentOnMissingPostReturnsNotFound() throws Exception {
        mockMvc.perform(post("/api/posts/999999/comments")
                        .with(httpBasic(DEMO, DEMO_PASSWORD))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"content":"Missing post"}
                                """))
                .andExpect(status().isNotFound());
    }

    /**
     * Verifies that the author can delete a comment.
     *
     * @throws Exception when MockMvc cannot perform the request
     */
    @Test
    void authorCanDeleteComment() throws Exception {
        Comment comment = addCommentAsDemo("Delete me");

        mockMvc.perform(delete("/api/posts/" + comment.getPost().getId() + "/comments/" + comment.getId())
                        .with(httpBasic(DEMO, DEMO_PASSWORD)))
                .andExpect(status().isNoContent());

        // The test transaction shares its persistence context across requests;
        // clear it so the follow-up GET reads the committed database state.
        entityManager.flush();
        entityManager.clear();

        mockMvc.perform(get("/api/posts/" + comment.getPost().getId())
                        .with(httpBasic(DEMO, DEMO_PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.comments.length()").value(1));
    }

    /**
     * Verifies that another user cannot delete a comment.
     *
     * @throws Exception when MockMvc cannot perform the request
     */
    @Test
    void nonAuthorCannotDeleteComment() throws Exception {
        registerOtherUser();
        Comment comment = addCommentAsDemo("Protected");

        mockMvc.perform(delete("/api/posts/" + comment.getPost().getId() + "/comments/" + comment.getId())
                        .with(httpBasic("other", DEMO_PASSWORD)))
                .andExpect(status().isForbidden());
    }
}
