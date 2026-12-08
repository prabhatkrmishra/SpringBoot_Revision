package com.example.demo.service;

import com.example.demo.dto.CommentRequest;
import com.example.demo.entity.Comment;

/**
 * Contract for adding and deleting comments on posts.
 *
 * <p>Controllers depend on this interface rather than on
 * {@link CommentServiceImpl}, so the web layer stays independent of the
 * persistence implementation and tests can substitute a stub.</p>
 */
public interface CommentService {

    /**
     * Adds a comment to a post on behalf of the authenticated user.
     *
     * @param postId   the post id
     * @param request  the validated comment body
     * @param username the author's login name
     * @return the saved comment
     * @throws PostNotFoundException when the post does not exist
     */
    Comment addComment(Long postId, CommentRequest request, String username);

    /**
     * Deletes a comment from a post on behalf of the authenticated user.
     *
     * <p>Only the author of the comment may delete it. A comment that does not
     * exist, or that belongs to a different post, is reported as missing so the
     * caller cannot probe for comments on other posts.</p>
     *
     * @param postId    the post id the comment must belong to
     * @param commentId the comment id
     * @param username  the requesting user's login name
     * @throws CommentNotFoundException           when the comment does not exist or
     *                                            does not belong to the given post
     * @throws ForbiddenCommentOperationException when the user is not the comment author
     */
    void deleteComment(Long postId, Long commentId, String username);
}
