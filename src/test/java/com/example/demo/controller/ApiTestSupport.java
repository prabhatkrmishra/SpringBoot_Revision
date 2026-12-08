package com.example.demo.controller;

import com.example.demo.dto.CommentRequest;
import com.example.demo.dto.RegisterRequest;
import com.example.demo.entity.Comment;
import com.example.demo.entity.Post;
import com.example.demo.repository.PostRepository;
import com.example.demo.service.CommentService;
import com.example.demo.service.UserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

/**
 * Shared setup for API tests: seeded data, Basic credentials, and rollback.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
abstract class ApiTestSupport {

    protected static final String DEMO = "demo";
    protected static final String DEMO_PASSWORD = "password";

    @Autowired
    protected MockMvc mockMvc;

    @Autowired
    protected PostRepository postRepository;

    @Autowired
    protected UserService userService;

    @Autowired
    protected CommentService commentService;

    /**
     * Returns the seeded post used by the tests.
     *
     * @return the seeded post
     */
    protected Post seededPost() {
        return postRepository.findAllWithAuthorAndTags().stream()
                .filter(post -> post.getTitle().equals("Getting started with Spring Boot"))
                .findFirst()
                .orElseThrow();
    }

    /**
     * Registers a second user so ownership checks can be exercised.
     */
    protected void registerOtherUser() {
        RegisterRequest request = new RegisterRequest();
        request.setUsername("other");
        request.setEmail("other@example.com");
        request.setFullName("Other User");
        request.setPassword(DEMO_PASSWORD);
        userService.register(request);
    }

    /**
     * Adds a comment to the seeded post as the demo user.
     *
     * @param content the comment text
     * @return the saved comment
     */
    protected Comment addCommentAsDemo(String content) {
        CommentRequest request = new CommentRequest();
        request.setContent(content);
        return commentService.addComment(seededPost().getId(), request, DEMO);
    }
}
