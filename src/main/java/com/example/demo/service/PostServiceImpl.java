package com.example.demo.service;

import com.example.demo.dto.PostRequest;
import com.example.demo.entity.Post;
import com.example.demo.entity.Tag;
import com.example.demo.entity.User;
import com.example.demo.repository.PostRepository;
import com.example.demo.repository.TagRepository;
import com.example.demo.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Default {@link PostService} implementation backed by JPA repositories.
 *
 * <p>Spring injects this bean wherever a {@link PostService} is requested.
 * Tag parsing and tag creation stay private to the implementation because
 * callers only need the post-level operation.</p>
 */
@Service
public class PostServiceImpl implements PostService {

    private final PostRepository postRepository;
    private final TagRepository tagRepository;
    private final UserRepository userRepository;

    /**
     * Creates the service with constructor injection.
     *
     * @param postRepository repository used to persist posts
     * @param tagRepository  repository used to reuse or create tags
     * @param userRepository repository used to resolve the author
     */
    public PostServiceImpl(PostRepository postRepository, TagRepository tagRepository, UserRepository userRepository) {
        this.postRepository = postRepository;
        this.tagRepository = tagRepository;
        this.userRepository = userRepository;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(readOnly = true)
    public List<Post> findAll() {
        return postRepository.findAllWithAuthorAndTags();
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(readOnly = true)
    public List<Post> findByTag(String tag) {
        return postRepository.findAllByTagName(tag);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional(readOnly = true)
    public Optional<Post> findDetailedById(Long id) {
        return postRepository.findDetailedById(id);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional
    public Post create(PostRequest request, String username) {
        User author = userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalStateException("User not found: " + username));

        Post post = new Post();
        post.setTitle(request.getTitle().trim());
        post.setContent(request.getContent().trim());
        author.addPost(post);

        addTags(post, request.getTags());

        return postRepository.save(post);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional
    public Post update(Long id, PostRequest request, String username) {
        Post post = findDetailedById(id)
                .orElseThrow(() -> new PostNotFoundException(id));
        requireAuthor(post, username);

        post.setTitle(request.getTitle().trim());
        post.setContent(request.getContent().trim());
        post.getTags().clear();
        addTags(post, request.getTags());

        return postRepository.save(post);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional
    public void delete(Long id, String username) {
        Post post = postRepository.findById(id)
                .orElseThrow(() -> new PostNotFoundException(id));
        requireAuthor(post, username);

        postRepository.delete(post);
    }

    /**
     * Rejects changes from users who did not write the post.
     *
     * @param post     the post being changed
     * @param username the authenticated user
     * @throws ForbiddenPostOperationException when the user is not the author
     */
    private void requireAuthor(Post post, String username) {
        if (!post.getAuthor().getUsername().equals(username)) {
            throw new ForbiddenPostOperationException(post.getId());
        }
    }

    /**
     * Parses the comma-separated tag input and attaches reusable tags to the post.
     *
     * @param post    the post being saved
     * @param rawTags the comma-separated tag input
     * @throws InvalidTagException when a tag name is longer than the database column
     */
    private void addTags(Post post, String rawTags) {
        if (rawTags == null || rawTags.isBlank()) {
            return;
        }

        String[] parts = rawTags.split(",");
        Set<String> names = new LinkedHashSet<>();

        for (String part : parts) {
            String name = part.trim();
            if (name.isEmpty()) {
                continue;
            }
            if (name.length() > Tag.MAX_NAME_LENGTH) {
                throw new InvalidTagException(
                        "Each tag must be at most " + Tag.MAX_NAME_LENGTH + " characters.");
            }
            names.add(name);
        }

        for (String name : names) {
            Tag tag = tagRepository.findByNameIgnoreCase(name).orElse(null);
            if (tag == null) {
                tag = new Tag();
                tag.setName(name);
                tag = tagRepository.save(tag);
            }
            post.addTag(tag);
        }
    }
}
