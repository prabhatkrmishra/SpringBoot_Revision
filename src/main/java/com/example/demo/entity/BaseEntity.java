package com.example.demo.entity;

import jakarta.persistence.Column;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.PrePersist;

import java.time.LocalDateTime;

/**
 * Shared identity and creation timestamp for the main persistent entities.
 *
 * <p>This is an abstract mapped superclass, not an entity. It does not create a
 * table of its own; instead, its fields become columns in every subclass table.
 * {@link #onCreate()} is a JPA lifecycle callback inherited by the subclasses,
 * so the timestamp rule is implemented once instead of in each entity.</p>
 */
@MappedSuperclass
public abstract class BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    /**
     * Assigns the creation timestamp before the first insert.
     *
     * <p>JPA invokes this inherited callback for every subclass instance. The
     * null check keeps the callback safe if a timestamp is already present.</p>
     */
    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }

    /**
     * Returns the entity identifier.
     *
     * @return the id
     */
    public Long getId() {
        return id;
    }

    /**
     * Returns the creation timestamp.
     *
     * @return the creation timestamp
     */
    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
