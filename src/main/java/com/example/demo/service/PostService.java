package com.example.demo.service;

import com.example.demo.dto.PostRequest;
import com.example.demo.entity.Post;

import java.util.List;
import java.util.Optional;

/**
 * Contract for feed, detail, and creation operations on posts.
 *
 * <p>Controllers depend on this interface rather than on
 * {@link PostServiceImpl}, so the web layer stays independent of the
 * persistence implementation and tests can substitute a stub.</p>
 */
public interface PostService {

    /**
     * Returns every post with the author and tags needed by the feed.
     *
     * @return posts ordered newest first
     */
    List<Post> findAll();

    /**
     * Returns posts that contain the given tag.
     *
     * @param tag the tag name
     * @return matching posts ordered newest first
     */
    List<Post> findByTag(String tag);

    /**
     * Loads one post with the associations needed by the detail response.
     *
     * @param id the post id
     * @return the post when found
     */
    Optional<Post> findDetailedById(Long id);

    /**
     * Creates a post for the authenticated user and resolves its tags.
     *
     * @param request  the validated post body
     * @param username the author's login name
     * @return the saved post
     * @throws InvalidTagException when a tag name is too long
     */
    Post create(PostRequest request, String username);

    /**
     * Replaces the title, body, and tags of an existing post.
     *
     * @param id       the post id
     * @param request  the validated post data
     * @param username the authenticated user
     * @return the updated post with its associations loaded
     * @throws PostNotFoundException           when the post does not exist
     * @throws ForbiddenPostOperationException when the user is not the author
     */
    Post update(Long id, PostRequest request, String username);

    /**
     * Deletes a post together with its comments.
     *
     * @param id       the post id
     * @param username the authenticated user
     * @throws PostNotFoundException           when the post does not exist
     * @throws ForbiddenPostOperationException when the user is not the author
     */
    void delete(Long id, String username);
}
