package com.example.demo.config;

import com.example.demo.dto.CommentRequest;
import com.example.demo.dto.PostRequest;
import com.example.demo.dto.RegisterRequest;
import com.example.demo.entity.Post;
import com.example.demo.entity.User;
import com.example.demo.repository.UserRepository;
import com.example.demo.service.CommentService;
import com.example.demo.service.PostService;
import com.example.demo.service.UserService;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Seeds one demo account and a small feed on first start.
 */
@Configuration
public class DataInitializer {

    /**
     * Creates demo data only when the users table is empty. The count check keeps restarts idempotent.
     *
     * @param userService       service used to create the demo account
     * @param postService       service used to create demo posts
     * @param commentService    service used to create a demo comment
     * @param userRepository    repository used to check for existing data
     * @return the startup runner
     */
    @Bean
    public CommandLineRunner initData(UserService userService,
                                      PostService postService,
                                      CommentService commentService,
                                      UserRepository userRepository) {
        return args -> {
            if (userRepository.count() > 0) {
                return;
            }

            User demo = userService.register(demoRegistration());
            Post firstPost = postService.create(postRequest(
                    "Getting started with Spring Boot",
                    "This demo shows a REST API, JPA relationships, MySQL persistence, and a static HTML frontend. "
                            + "Sign in with demo / password and create a post.",
                    "spring, java, boot"
            ), demo.getUsername());
            postService.create(postRequest(
                    "Mapping JPA relationships",
                    "User has one profile, one user writes many posts, each post has many comments, "
                            + "and posts share tags through a many-to-many join table.",
                    "jpa, hibernate, mysql"
            ), demo.getUsername());

            CommentRequest comment = new CommentRequest();
            comment.setContent("Welcome to the demo! Sign in and add your own post.");
            commentService.addComment(firstPost.getId(), comment, demo.getUsername());
        };
    }

    /**
     * Builds the demo account registration request.
     *
     * @return the demo registration request
     */
    private RegisterRequest demoRegistration() {
        RegisterRequest request = new RegisterRequest();
        request.setUsername("demo");
        request.setEmail("demo@example.com");
        request.setFullName("Demo User");
        request.setPassword("password");
        return request;
    }

    /**
     * Builds a post request for seed data.
     *
     * @param title   the post title
     * @param content the post body
     * @param tags    comma-separated tag names
     * @return the post request
     */
    private PostRequest postRequest(String title, String content, String tags) {
        PostRequest request = new PostRequest();
        request.setTitle(title);
        request.setContent(content);
        request.setTags(tags);
        return request;
    }
}
