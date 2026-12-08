package com.example.demo.controller;

import com.example.demo.dto.CommentRequest;
import com.example.demo.dto.CommentResponse;
import com.example.demo.entity.Comment;
import com.example.demo.service.CommentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

/**
 * JSON API for comments on a post.
 *
 * <p>Every route is scoped to a post: the comment is accepted or rejected only
 * when it belongs to the post id in the path, and deleting requires the
 * authenticated user to be the comment author.</p>
 */
@RestController
@RequestMapping("/api/posts/{postId}/comments")
public class CommentController {

    private final CommentService commentService;

    /**
     * Creates the controller with constructor injection.
     *
     * @param commentService service used for comments
     */
    public CommentController(CommentService commentService) {
        this.commentService = commentService;
    }

    /**
     * Adds a comment to the post on behalf of the authenticated user.
     *
     * @param postId         the post id from the path
     * @param request        the validated comment payload
     * @param authentication the current principal
     * @return the created comment with a {@code Location} header
     */
    @PostMapping
    public ResponseEntity<CommentResponse> addComment(@PathVariable("postId") Long postId,
                                                      @Valid @RequestBody CommentRequest request,
                                                      Authentication authentication) {
        Comment comment = commentService.addComment(postId, request, authentication.getName());
        return ResponseEntity.created(URI.create("/api/posts/" + postId + "/comments/" + comment.getId()))
                .body(CommentResponse.from(comment));
    }

    /**
     * Deletes a comment from the post.
     *
     * @param postId         the post id from the path
     * @param commentId      the comment id from the path
     * @param authentication the current principal, which must be the comment author
     */
    @DeleteMapping("/{commentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteComment(@PathVariable("postId") Long postId,
                              @PathVariable("commentId") Long commentId,
                              Authentication authentication) {
        commentService.deleteComment(postId, commentId, authentication.getName());
    }
}
