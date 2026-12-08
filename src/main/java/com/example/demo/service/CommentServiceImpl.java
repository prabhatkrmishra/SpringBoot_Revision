package com.example.demo.service;

import com.example.demo.dto.CommentRequest;
import com.example.demo.entity.Comment;
import com.example.demo.entity.Post;
import com.example.demo.entity.User;
import com.example.demo.repository.CommentRepository;
import com.example.demo.repository.PostRepository;
import com.example.demo.repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Default {@link CommentService} implementation backed by JPA repositories.
 *
 * <p>Spring injects this bean wherever a {@link CommentService} is requested.</p>
 */
@Service
public class CommentServiceImpl implements CommentService {

    private final CommentRepository commentRepository;
    private final PostRepository postRepository;
    private final UserRepository userRepository;

    /**
     * Creates the service with constructor injection.
     *
     * @param commentRepository repository used to persist comments
     * @param postRepository    repository used to resolve the post
     * @param userRepository    repository used to resolve the author
     */
    public CommentServiceImpl(CommentRepository commentRepository, PostRepository postRepository, UserRepository userRepository) {
        this.commentRepository = commentRepository;
        this.postRepository = postRepository;
        this.userRepository = userRepository;
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional
    public Comment addComment(Long postId, CommentRequest request, String username) {
        Post post = postRepository.findById(postId)
                .orElseThrow(() -> new PostNotFoundException(postId));
        User author = userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalStateException("User not found: " + username));

        Comment comment = new Comment();
        comment.setContent(request.getContent().trim());
        post.addComment(comment);
        comment.setAuthor(author);

        return commentRepository.save(comment);
    }

    /**
     * {@inheritDoc}
     */
    @Override
    @Transactional
    public void deleteComment(Long postId, Long commentId, String username) {
        Comment comment = commentRepository.findById(commentId)
                .orElseThrow(() -> new CommentNotFoundException(commentId));
        if (!comment.getPost().getId().equals(postId)) {
            throw new CommentNotFoundException(commentId);
        }
        if (!comment.getAuthor().getUsername().equals(username)) {
            throw new ForbiddenCommentOperationException(commentId);
        }
        comment.getPost().removeComment(comment);
    }
}
