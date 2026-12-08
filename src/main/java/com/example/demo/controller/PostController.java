package com.example.demo.controller;

import com.example.demo.dto.CommentResponse;
import com.example.demo.dto.PostRequest;
import com.example.demo.dto.PostResponse;
import com.example.demo.dto.PostSummaryResponse;
import com.example.demo.entity.Comment;
import com.example.demo.entity.Post;
import com.example.demo.entity.Tag;
import com.example.demo.service.ForbiddenPostOperationException;
import com.example.demo.service.PostNotFoundException;
import com.example.demo.service.PostService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.List;

/**
 * JSON API for posts.
 *
 * <p>Every response uses its own DTO so entities and their lazy associations
 * never leak into the response body.</p>
 *
 * <p>{@code SecurityConfig} secures these endpoints with stateless HTTP Basic
 * authentication.</p>
 */
@RestController
@RequestMapping("/api/posts")
public class PostController {

    private final PostService postService;

    /**
     * Creates the controller with constructor injection.
     *
     * @param postService service used for all post operations
     */
    public PostController(PostService postService) {
        this.postService = postService;
    }

    /**
     * Returns the feed, optionally filtered by tag.
     *
     * @param tag optional tag name
     * @return post summaries ordered newest first
     */
    @GetMapping
    public List<PostSummaryResponse> listPosts(@RequestParam(name = "tag", required = false) String tag) {
        String filter = tag == null ? "" : tag.trim();
        List<Post> posts = filter.isEmpty()
                ? postService.findAll()
                : postService.findByTag(filter);

        return posts.stream()
                .map(PostController::toSummary)
                .toList();
    }

    /**
     * Returns one post with its content and comments.
     *
     * @param id the post id
     * @return the post detail
     * @throws PostNotFoundException when the post does not exist
     */
    @GetMapping("/{id}")
    public PostResponse getPost(@PathVariable("id") Long id) {
        Post post = postService.findDetailedById(id)
                .orElseThrow(() -> new PostNotFoundException(id));

        return toDetail(post);
    }

    /**
     * Creates a post for the authenticated user.
     *
     * @param request        the validated post body
     * @param authentication the current principal
     * @return 201 with the created post and its Location
     */
    @PostMapping
    public ResponseEntity<PostResponse> createPost(@Valid @RequestBody PostRequest request,
                                                   Authentication authentication) {
        Post post = postService.create(request, authentication.getName());
        PostResponse detail = toDetail(post);

        return ResponseEntity
                .created(URI.create("/api/posts/" + post.getId()))
                .body(detail);
    }

    /**
     * Replaces the title, body, and tags of a post written by the authenticated user.
     *
     * @param id             the post id
     * @param request        the validated post body
     * @param authentication the current principal
     * @return the updated post
     * @throws PostNotFoundException           when the post does not exist
     * @throws ForbiddenPostOperationException when the user is not the author
     */
    @PutMapping("/{id}")
    public PostResponse replacePost(@PathVariable("id") Long id,
                                    @Valid @RequestBody PostRequest request,
                                    Authentication authentication) {
        return toDetail(postService.update(id, request, authentication.getName()));
    }

    /**
     * Deletes a post and its comments when the authenticated user is the author.
     *
     * @param id             the post id
     * @param authentication the current principal
     * @throws PostNotFoundException           when the post does not exist
     * @throws ForbiddenPostOperationException when the user is not the author
     */
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deletePost(@PathVariable("id") Long id, Authentication authentication) {
        postService.delete(id, authentication.getName());
    }

    /**
     * Maps an entity to the feed representation.
     *
     * @param post the post
     * @return the summary
     */
    private static PostSummaryResponse toSummary(Post post) {
        return new PostSummaryResponse(
                post.getId(),
                post.getTitle(),
                post.getAuthor().getUsername(),
                post.getCreatedAt(),
                tagNames(post));
    }

    /**
     * Maps an entity to the detailed representation.
     *
     * @param post the post
     * @return the detail
     */
    private static PostResponse toDetail(Post post) {
        // The entity graph joins two collections, so the bag repeats each
        // comment once per tag. Distinct keeps the ordered comment list stable.
        List<CommentResponse> comments = post.getComments().stream()
                .distinct()
                .map(PostController::toComment)
                .toList();

        return new PostResponse(
                post.getId(),
                post.getTitle(),
                post.getContent(),
                post.getAuthor().getUsername(),
                post.getCreatedAt(),
                tagNames(post),
                comments);
    }

    /**
     * Maps a comment entity to its response record.
     *
     * @param comment the comment
     * @return the response
     */
    private static CommentResponse toComment(Comment comment) {
        return new CommentResponse(
                comment.getId(),
                comment.getContent(),
                comment.getAuthor().getUsername(),
                comment.getCreatedAt());
    }

    /**
     * Returns the tag names in a stable order.
     *
     * @param post the post
     * @return sorted tag names
     */
    private static List<String> tagNames(Post post) {
        return post.getTags().stream()
                .map(Tag::getName)
                .sorted()
                .toList();
    }
}
