package com.example.demo.repository;

import com.example.demo.entity.User;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Database access for users.
 *
 * <p>Spring Data JPA generates the implementation at runtime, so services
 * depend on this interface and never write a DAO class by hand.</p>
 */
@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    /**
     * Finds a user by login name and fetches the profile in the same query.
     *
     * @param username the login name
     * @return the user when found
     */
    @EntityGraph(attributePaths = "profile")
    Optional<User> findByUsername(String username);

    /**
     * Checks whether a login name already exists.
     *
     * @param username the login name
     * @return true when the login name is taken
     */
    boolean existsByUsername(String username);

    /**
     * Checks whether an email address already exists.
     *
     * @param email the email address
     * @return true when the email address is taken
     */
    boolean existsByEmail(String email);
}
