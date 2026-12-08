---
title: "Spring Data JPA and MySQL"
subtitle: "Short-term refresh · 2 of 7 · Project-based notes"
---

JPA is the object layer; MySQL is the database. Hibernate translates entity
state into SQL, Spring Data JPA removes most repository boilerplate, and
`@Transactional` decides where a unit of work begins and ends. The controllers
are REST-only, so the transaction boundary matters for a second reason: they map
entities to response DTOs after the service method returns.

## The layers

| Layer | Job | In this project |
| --- | --- | --- |
| JDBC driver | Opens connections and sends SQL | `mysql-connector-j`, `driver-class-name` |
| Hibernate | Maps entities to tables and generates SQL | `spring-boot-starter-data-jpa` |
| Spring Data JPA | Implements repository interfaces | `JpaRepository` subinterfaces |
| Spring transaction support | Begins, commits, or rolls back | `@Transactional` on services |
| REST controller | Validates input and maps entities to response DTOs | `PostController`, `CommentController` |

The URL is `jdbc:mysql://...` because JDBC is the transport, but the application
code works with entities and repositories, not `ResultSet`. The controller never
injects a repository: it calls a service interface and receives entities that it
converts to records.

## Entity mapping

```java
@Entity
@Table(name = "posts")
public class Post extends BaseEntity {

    @Column(nullable = false, length = 150)
    private String title;

    @Column(nullable = false, columnDefinition = "TEXT")
    private String content;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "author_id", nullable = false)
    private User author;
}
```

[Open `Post.java:27`](../../src/main/java/com/example/demo/entity/Post.java)

| Annotation | Meaning | Example |
| --- | --- | --- |
| `@Entity` | This class maps to a table | `User`, `Post`, `Comment`, `Tag`, `Profile` |
| `@Table` | Explicit table name | `@Table(name = "posts")` |
| `@Id` | Primary key | In `BaseEntity.java:23` |
| `@GeneratedValue` | Database-generated key | `IDENTITY` with MySQL auto-increment |
| `@Column` | Column constraints and length | `nullable`, `unique`, `length` |
| `@MappedSuperclass` | Shares fields with subclasses, no table of its own | `BaseEntity.java:20` |
| `@OrderBy` | Orders a fetched collection | `Post.comments` by `createdAt ASC` (`Post.java:40`) |
| `@PrePersist` | Callback before the first insert | `BaseEntity.onCreate()` (`BaseEntity.java:36`) |

`BaseEntity` is the project's abstract mapped superclass:

```java
@MappedSuperclass
public abstract class BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @PrePersist
    protected void onCreate() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
    }
}
```

[Open `BaseEntity.java:20`](../../src/main/java/com/example/demo/entity/BaseEntity.java)

`User`, `Post`, and `Comment` extend it. No extra table is created; `id` and
`created_at` simply appear in each subclass table. `Tag` and `Profile` have no
creation timestamp, so they keep their own `id` field.

## Relationships in this project

| Relationship | Cardinality | Owning side | Mapping |
| --- | --- | --- | --- |
| User - Profile | 1:1 | `User.profile` | `@OneToOne` + `@JoinColumn(profile_id)` |
| User - Post | 1:N | `Post.author` | `@ManyToOne` on the child; `User.posts` is `mappedBy` |
| Post - User | N:1 | `Post.author` | `@ManyToOne(fetch = LAZY, optional = false)` |
| Post - Comment | 1:N | `Comment.post` | `@ManyToOne` on the child; `Post.comments` is `mappedBy` |
| Comment - User | N:1 | `Comment.author` | `@ManyToOne` |
| Post - Tag | M:N | `Post.tags` | `@ManyToMany` + `@JoinTable(post_tags)` |

[Open `User.java:22`](../../src/main/java/com/example/demo/entity/User.java) ·
[Open `Comment.java:17`](../../src/main/java/com/example/demo/entity/Comment.java) ·
[Open `Tag.java:20`](../../src/main/java/com/example/demo/entity/Tag.java)

The owning side is the side that writes the foreign key or join row. The inverse
side uses `mappedBy` and is not persisted on its own. The many-to-many mapping
lives on `Post.tags`; `Tag.posts` is the inverse side:

```java
@ManyToMany(fetch = FetchType.LAZY)
@JoinTable(
        name = "post_tags",
        joinColumns = @JoinColumn(name = "post_id"),
        inverseJoinColumns = @JoinColumn(name = "tag_id")
)
private Set<Tag> tags = new LinkedHashSet<>();
```

[Open `Post.java:43`](../../src/main/java/com/example/demo/entity/Post.java)

Cascade and orphan removal are declared on the owning associations:

| Association | Cascade | `orphanRemoval` | Effect |
| --- | --- | --- | --- |
| `User.profile` | `ALL` | `true` | Saving a user saves the profile; replacing it deletes the old row |
| `User.posts` | `ALL` | `true` | Deleting a user deletes their posts |
| `Post.comments` | `ALL` | `true` | Deleting a post deletes its comments; removing a comment from the list deletes it |
| `Post.tags` | none | not applicable | Deleting a post removes the `post_tags` join rows, not the tags |

[Open `User.java:33`](../../src/main/java/com/example/demo/entity/User.java) ·
[Open `Post.java:39`](../../src/main/java/com/example/demo/entity/Post.java)

Keep both sides of a bidirectional association in sync in the entity helper:

```java
public void addPost(Post post) {
    posts.add(post);
    post.setAuthor(this);
}

public void addTag(Tag tag) {
    tags.add(tag);
    tag.getPosts().add(this);
}
```

[Open `User.java:51`](../../src/main/java/com/example/demo/entity/User.java) ·
[Open `Post.java:81`](../../src/main/java/com/example/demo/entity/Post.java)

## Repositories

```java
public interface PostRepository extends JpaRepository<Post, Long> {

    @EntityGraph(attributePaths = {"author", "tags"})
    @Query("select distinct p from Post p order by p.createdAt desc")
    List<Post> findAllWithAuthorAndTags();
}
```

[Open `PostRepository.java:27`](../../src/main/java/com/example/demo/repository/PostRepository.java)

Spring Data generates the implementation. You declare either a derived query
method name or a JPQL query:

| Style | Example | Project |
| --- | --- | --- |
| Derived query | `findByUsername`, `existsByEmail`, `findByNameIgnoreCase` | `UserRepository.java:26`, `TagRepository.java:24` |
| JPQL | `select distinct p from Post p ...` | `PostRepository.java:28` |
| Fetch plan | `@EntityGraph(attributePaths = ...)` | `PostRepository.java:27` |
| Parameter binding | `@Param("id")` | `PostRepository.java:39` |

The call path is
`PostController -> PostService -> PostServiceImpl -> PostRepository`. The
controller declares the interface, so it compiles against the use-case contract;
the implementation owns the transaction and decides which repository query and
fetch graph to use.

Built-in CRUD methods inherited from `JpaRepository`:

```java
repository.save(entity);        // insert or update
repository.findById(id);        // Optional<T>
repository.findAll();           // List<T>
repository.count();             // long
repository.deleteById(id);      // delete by primary key
repository.existsById(id);      // boolean
```

This project uses `save` in the services, `findById` in
`CommentServiceImpl.java:44` and `PostServiceImpl.java:115`, `delete` in
`PostServiceImpl.java:119`, `count` in `DataInitializer.java:37`, and the custom
finders above. Comment deletion removes the comment from the parent collection
and lets `orphanRemoval` issue the delete on flush.

## Transactions

```java
@Transactional(readOnly = true)
public List<Post> findAll() {
    return postRepository.findAllWithAuthorAndTags();
}

@Transactional
public Post create(PostRequest request, String username) {
    ...
}
```

[Open `PostServiceImpl.java:49`](../../src/main/java/com/example/demo/service/PostServiceImpl.java) ·
[Open `PostServiceImpl.java:76`](../../src/main/java/com/example/demo/service/PostServiceImpl.java)

- `@Transactional` starts a transaction before the method and commits after it
  returns; a runtime exception rolls it back.
- `readOnly = true` is a hint for the provider and a guard against accidental
  writes.
- Spring wraps the bean in a proxy. A call from another method **inside the same
  class** does not pass through the proxy, so the inner method's annotation is
  ignored unless an outer transaction already exists.
- `UserServiceImpl.updateProfile` calls `getByUsername` internally, but
  `updateProfile` is itself transactional, so the work still runs in one
  transaction.

The controller is outside that transaction. By the time `PostController` maps a
`Post` to `PostResponse`, the service has committed and the persistence context
is closed, so every association the mapper touches must already be loaded.

## Fetching, N+1, and `open-in-view`

Associations are `LAZY` by default in this project. Loading a list of posts and
then touching `post.getAuthor()` for each row would cause one query for the list
plus one per author: the **N+1 problem**.

The project avoids it with `@EntityGraph` on the feed, detail, and tag queries.
The feed fetches `author` and `tags`; the detail query also fetches
`author.profile`, `comments`, and `comments.author`. `UserRepository.findByUsername`
fetches `profile` so `UserResponse.from` can read the profile after the
transaction closes.

[Open `PostRepository.java:27`](../../src/main/java/com/example/demo/repository/PostRepository.java) ·
[Open `PostRepository.java:37`](../../src/main/java/com/example/demo/repository/PostRepository.java) ·
[Open `UserRepository.java:25`](../../src/main/java/com/example/demo/repository/UserRepository.java)

`open-in-view: false` closes the persistence context when the service transaction
ends, before the controller maps the entity. That is a deliberate boundary: the
repository must fetch everything the response DTO reads. `PostController.toDetail`
reads `post.getAuthor().getUsername()`, `post.getCreatedAt()`, `post.getTags()`,
and each comment's `getAuthor().getUsername()`; an unfetched association fails
with `LazyInitializationException` during mapping.

[Open `PostController.java:158`](../../src/main/java/com/example/demo/controller/PostController.java)

`Post.tags` is a `Set`, which avoids the multiple-bag fetch problem that two
`List` collections would cause. The detail graph still joins two collections
(`tags` and `comments`), so the result rows repeat each comment once per tag;
the controller de-duplicates the stream with `distinct()`.

[Open `PostController.java:161`](../../src/main/java/com/example/demo/controller/PostController.java)

## Schema and databases

| Environment | Database | Schema strategy |
| --- | --- | --- |
| Runtime | MySQL 8.4 on host port 3307 | `ddl-auto: update` |
| Tests | H2 in MySQL mode, in memory | `ddl-auto: create-drop` |

The `@DataJpaTest` slice plus `@ActiveProfiles("test")` replaces the configured
datasource with an embedded H2 instance, so the repository tests do not need
Docker.

[Open `RelationshipMappingTest.java:19`](../../src/test/java/com/example/demo/repository/RelationshipMappingTest.java) ·
[Open `application-test.yaml`](../../src/test/resources/application-test.yaml)

`ddl-auto: update` is convenient for a demo but not a migration strategy. In a
real service, use Flyway or Liquibase and set `ddl-auto: validate`.

## Gotchas

- **Bidirectional sync:** add to both sides, or the in-memory graph and the
  database disagree.
- **Lazy loading after the transaction:** with `open-in-view: false`, a lazy
  association touched while mapping to a DTO throws `LazyInitializationException`
  unless the repository fetched it.
- **Entity `equals`/`hashCode`:** do not generate them from a mutable,
  generated id; use a stable business key or keep entities out of sets/maps.
- **Cascade is not delete-anywhere:** `orphanRemoval` and `CascadeType.ALL` on
  `Post.comments` and `User.posts` mean removing the parent removes the
  children. Use them deliberately.
- **`@Query` counts:** `select distinct` is needed when a join multiplies rows.
- **Pagination:** not implemented here; `Pageable` and `Page<T>` are the usual
  next step.

## 60-second self-check

1. Which side owns the `Post` - `Tag` association, and what table stores it?
2. Why does `BaseEntity` use `@MappedSuperclass` instead of `@Entity`?
3. What problem does `@EntityGraph` solve?
4. Why is `open-in-view` disabled, and what must the repository fetch instead?
5. What happens to a `@Transactional` annotation on a method called from the
   same class?
6. Which database do `@DataJpaTest` tests use?
