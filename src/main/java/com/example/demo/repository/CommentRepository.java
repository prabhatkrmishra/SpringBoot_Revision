package com.example.demo.repository;

import com.example.demo.entity.Comment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * Database access for comments.
 *
 * <p>Spring Data JPA generates the implementation at runtime, so services
 * depend on this interface and never write a DAO class by hand.</p>
 */
@Repository
public interface CommentRepository extends JpaRepository<Comment, Long> {
}
