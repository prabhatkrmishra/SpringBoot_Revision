package com.example.demo.repository;

import com.example.demo.entity.Post;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Database access for posts.
 *
 * <p>Spring Data JPA generates the implementation at runtime, so services
 * depend on this interface and never write a DAO class by hand.</p>
 */
@Repository
public interface PostRepository extends JpaRepository<Post, Long> {

    /**
     * Loads every post with its author and tags for the feed.
     *
     * @return posts ordered newest first
     */
    @EntityGraph(attributePaths = {"author", "tags"})
    @Query("select distinct p from Post p order by p.createdAt desc")
    List<Post> findAllWithAuthorAndTags();

    /**
     * Loads one post with every association used by the detail response.
     *
     * @param id the post id
     * @return the post when found
     */
    @EntityGraph(attributePaths = {"author", "author.profile", "tags", "comments", "comments.author"})
    @Query("select distinct p from Post p where p.id = :id")
    Optional<Post> findDetailedById(@Param("id") Long id);

    /**
     * Loads posts that contain the given tag.
     *
     * @param tag the tag name, matched case-insensitively
     * @return matching posts ordered newest first
     */
    @EntityGraph(attributePaths = {"author", "tags"})
    @Query("select distinct p from Post p join p.tags t where lower(t.name) = lower(:tag) order by p.createdAt desc")
    List<Post> findAllByTagName(@Param("tag") String tag);
}
