package com.example.demo.repository;

import com.example.demo.entity.Comment;
import com.example.demo.entity.Post;
import com.example.demo.entity.Profile;
import com.example.demo.entity.Tag;
import com.example.demo.entity.User;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies the JPA mappings between users, profiles, posts, comments, and tags.
 */
@DataJpaTest
@ActiveProfiles("test")
class RelationshipMappingTest {

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PostRepository postRepository;

    @Autowired
    private TagRepository tagRepository;

    @Autowired
    private CommentRepository commentRepository;

    @Autowired
    private EntityManager entityManager;

    /**
     * Verifies that a user is persisted with a one-to-one profile and reloaded
     * with that profile still attached.
     */
    @Test
    void userHasOneToOneProfile() {
        Profile profile = new Profile();
        profile.setFullName("Test User");
        profile.setBio("bio");

        User user = new User();
        user.setUsername("tester");
        user.setEmail("tester@example.com");
        user.setPassword("hash");
        user.setProfile(profile);

        userRepository.save(user);
        flushAndClear();

        User reloaded = userRepository.findByUsername("tester").orElseThrow();

        assertThat(reloaded.getProfile()).isNotNull();
        assertThat(reloaded.getProfile().getFullName()).isEqualTo("Test User");
        assertThat(reloaded.getCreatedAt()).isNotNull();
    }

    /**
     * Verifies the post graph end to end: the user authors the post, the post
     * owns comments and tags, and the comment points back to its author and post.
     * It also checks case-insensitive tag filtering and the inverse side of the
     * many-to-many association.
     */
    @Test
    void postGraphMapsAuthorCommentsAndTags() {
        Profile profile = new Profile();
        profile.setFullName("Test User");
        profile.setBio("bio");

        User user = new User();
        user.setUsername("tester");
        user.setEmail("tester@example.com");
        user.setPassword("hash");
        user.setProfile(profile);
        userRepository.save(user);

        Post post = new Post();
        post.setTitle("Test Post");
        post.setContent("Test content");
        post.setAuthor(user);

        Tag tag = new Tag();
        tag.setName("spring");
        tagRepository.save(tag);
        post.addTag(tag);
        postRepository.save(post);

        Comment comment = new Comment();
        comment.setContent("Test comment");
        comment.setAuthor(user);
        post.addComment(comment);
        commentRepository.save(comment);

        Long postId = post.getId();
        flushAndClear();

        Post reloaded = postRepository.findDetailedById(postId).orElseThrow();

        assertThat(reloaded.getAuthor().getUsername()).isEqualTo("tester");
        assertThat(reloaded.getAuthor().getCreatedAt()).isNotNull();
        assertThat(reloaded.getCreatedAt()).isNotNull();
        assertThat(reloaded.getComments()).hasSize(1);
        assertThat(reloaded.getComments().get(0).getAuthor().getUsername()).isEqualTo("tester");
        assertThat(reloaded.getComments().get(0).getCreatedAt()).isNotNull();
        assertThat(reloaded.getTags()).extracting(Tag::getName).contains("spring");
        assertThat(postRepository.findAllByTagName("SPRING"))
                .extracting(Post::getId)
                .contains(postId);

        Tag reloadedTag = tagRepository.findByNameIgnoreCase("spring").orElseThrow();
        assertThat(reloadedTag.getPosts())
                .extracting(Post::getId)
                .contains(postId);
    }

    /**
     * Flushes pending changes and clears the persistence context so the next
     * query must read the persisted state from the database.
     */
    private void flushAndClear() {
        entityManager.flush();
        entityManager.clear();
    }
}
