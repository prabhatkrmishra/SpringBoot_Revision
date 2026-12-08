package com.example.demo.repository;

import com.example.demo.entity.Tag;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Database access for tags.
 *
 * <p>Spring Data JPA generates the implementation at runtime, so services
 * depend on this interface and never write a DAO class by hand.</p>
 */
@Repository
public interface TagRepository extends JpaRepository<Tag, Long> {

    /**
     * Finds a tag by name without case sensitivity.
     *
     * @param name the tag name
     * @return the tag when found
     */
    Optional<Tag> findByNameIgnoreCase(String name);
}
