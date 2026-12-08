---
title: "OOP Design in the Project"
subtitle: "Short-term refresh · 6 of 7 · Project-based notes"
---

The project is small, but the object-oriented decisions are deliberate:
encapsulated entities, immutable response records, service contracts, an abstract
mapped superclass, and composition through the controller → service → repository
stack.

## The four pillars

| Pillar | Definition | Where it appears |
| --- | --- | --- |
| Encapsulation | Hide state; expose behavior through methods | Entities with private fields and accessors; request DTOs; response records |
| Abstraction | Expose the essential contract, hide the implementation | `JpaRepository`, `PostService`, `UserDetailsService`, `PasswordEncoder` |
| Inheritance | Reuse and specialize behavior through a parent type | `User`, `Post`, `Comment` extend `BaseEntity`; exceptions extend `RuntimeException` |
| Polymorphism | One type, several runtime implementations | Spring injects `PostServiceImpl` as `PostService` and `BCryptPasswordEncoder` as `PasswordEncoder`; repository proxies; `Authentication` |

## Encapsulation

```java
@Entity
@Table(name = "posts")
public class Post extends BaseEntity {

    @Column(nullable = false, length = 150)
    private String title;

    private String content;

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
}
```

[Open `Post.java:27`](../../src/main/java/com/example/demo/entity/Post.java)

The fields are private. Callers go through methods, so the class controls how
state changes. The relationship helpers keep the object graph consistent:

```java
public void addComment(Comment comment) {
    comments.add(comment);
    comment.setPost(this);
}
```

[Open `Post.java:62`](../../src/main/java/com/example/demo/entity/Post.java) ·
[Open `User.java:51`](../../src/main/java/com/example/demo/entity/User.java)

Request DTOs (`PostRequest`, `RegisterRequest`, `CommentRequest`,
`ProfileRequest`) are also encapsulated: private fields, accessors, and Bean
Validation constraints. They carry input into the service but never expose an
entity.

Response DTOs go one step further. They are records, so their components are
`private final`, there are no setters, and Jackson serializes them directly:

```java
public record PostSummaryResponse(
        Long id,
        String title,
        String author,
        LocalDateTime createdAt,
        List<String> tags) {
}
```

[Open `PostSummaryResponse.java:15`](../../src/main/java/com/example/demo/dto/PostSummaryResponse.java) ·
[Open `PostResponse.java:17`](../../src/main/java/com/example/demo/dto/PostResponse.java)

`PostResponse` and `CommentResponse` are built in the controller from entities,
so the immutable record, not the entity, is what leaves the controller.

## Abstraction and interfaces

```java
public interface PostService {
    List<Post> findAll();
    List<Post> findByTag(String tag);
    Optional<Post> findDetailedById(Long id);
    Post create(PostRequest request, String username);
    Post update(Long id, PostRequest request, String username);
    void delete(Long id, String username);
}
```

[Open `PostService.java:16`](../../src/main/java/com/example/demo/service/PostService.java)

```java
@Service
public class PostServiceImpl implements PostService {
    ...
}
```

[Open `PostServiceImpl.java:25`](../../src/main/java/com/example/demo/service/PostServiceImpl.java)

Controllers depend on the interface:

```java
private final PostService postService;

public PostController(PostService postService) {
    this.postService = postService;
}
```

[Open `PostController.java:51`](../../src/main/java/com/example/demo/controller/PostController.java)

That is the dependency-inversion idea in practice: the web layer knows the
contract, not the JPA implementation. Transaction annotations live on the
implementation because they are a persistence concern, not part of the service
contract.

## The request path

```text
HTTP request
  → PostController          validates input, maps entities to response records
  → PostService             interface: the use-case contract
  → PostServiceImpl         transaction boundary and business rules
  → PostRepository          Spring Data proxy, JPQL and @EntityGraph
  → Hibernate / MySQL
```

Each step depends only on the next contract, not on a concrete class:

- `PostController` holds a `PostService`, so a test can pass a stub without
  starting a database.
- `PostServiceImpl` holds repository interfaces, so unit tests can mock them.
- `PostRepository` is implemented by Spring Data at runtime and tested through
  `@DataJpaTest` against H2.
- `PostApiTest`, `CommentApiTest`, and `AuthApiTest` drive the full stack with
  MockMvc and the `test` profile; `RelationshipMappingTest` exercises the
  mappings directly.

[Open `ApiTestSupport.java`](../../src/test/java/com/example/demo/controller/ApiTestSupport.java) ·
[Open `RelationshipMappingTest.java:19`](../../src/test/java/com/example/demo/repository/RelationshipMappingTest.java)

The same pattern appears in the framework:

| Interface | Implementation injected by Spring |
| --- | --- |
| `PasswordEncoder` | `BCryptPasswordEncoder` |
| `UserDetailsService` | `CustomUserDetailsService` |
| `JpaRepository` subinterfaces | Generated Spring Data proxies |
| `Authentication` | `UsernamePasswordAuthenticationToken` |

[Open `SecurityConfig.java:37`](../../src/main/java/com/example/demo/config/SecurityConfig.java) ·
[Open `CustomUserDetailsService.java:19`](../../src/main/java/com/example/demo/auth/CustomUserDetailsService.java)

## Inheritance and the abstract class

`BaseEntity` is the only application abstract class:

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

    public Long getId() { return id; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
```

[Open `BaseEntity.java:20`](../../src/main/java/com/example/demo/entity/BaseEntity.java)

`User`, `Post`, and `Comment` extend it. Benefits:

- One identity and timestamp implementation instead of three copies.
- The `@PrePersist` callback is inherited, so the timestamp rule cannot be
  forgotten in a subclass.
- `@MappedSuperclass` contributes columns to each subclass table; it does not
  create a base table or a discriminator column.
- The class is abstract because a bare `BaseEntity` has no domain meaning.

`Tag` and `Profile` do not extend it because they have no creation timestamp;
forcing them into the hierarchy would add an unwanted `created_at` column.

## Exceptions as a small hierarchy

The service layer throws domain exceptions that all extend `RuntimeException`:

| Exception | HTTP status | Meaning |
| --- | --- | --- |
| `PostNotFoundException` | 404 | The requested post does not exist |
| `CommentNotFoundException` | 404 | The comment is missing or belongs to another post |
| `ForbiddenPostOperationException` | 403 | The user is not the post author |
| `ForbiddenCommentOperationException` | 403 | The user is not the comment author |

```java
@ResponseStatus(HttpStatus.NOT_FOUND)
public class PostNotFoundException extends RuntimeException {

    public PostNotFoundException(Long postId) {
        super("Post not found: " + postId);
    }
}
```

[Open `PostNotFoundException.java:10`](../../src/main/java/com/example/demo/service/PostNotFoundException.java) ·
[Open `ForbiddenPostOperationException.java:10`](../../src/main/java/com/example/demo/service/ForbiddenPostOperationException.java) ·
[Open `CommentNotFoundException.java:11`](../../src/main/java/com/example/demo/service/CommentNotFoundException.java) ·
[Open `ForbiddenCommentOperationException.java:11`](../../src/main/java/com/example/demo/service/ForbiddenCommentOperationException.java)

Inheritance gives them one superclass and one unchecked contract;
`@ResponseStatus` lets Spring translate each runtime type without a controller
`try/catch`. The service stays focused on the rule, and the HTTP mapping is
declarative.

## Interface vs abstract class

| Question | Interface | Abstract class |
| --- | --- | --- |
| Can it hold state? | No instance fields (constants only) | Yes |
| Can it have constructors? | No | Yes |
| Can a class extend more than one? | Yes, multiple interfaces | No, one superclass |
| When to use | A contract shared by unrelated classes | Shared state/behavior in a close family |
| Project example | `PostService`, `PasswordEncoder` | `BaseEntity` |

Rule of thumb: use an interface for **what** a type can do; use an abstract class
for **shared implementation** in a real inheritance relationship.

## Polymorphism

Polymorphism means the call site depends on the declared type, while the runtime
object decides the behavior.

```java
public UserServiceImpl(UserRepository userRepository,
                       PasswordEncoder passwordEncoder) {
    this.userRepository = userRepository;
    this.passwordEncoder = passwordEncoder;
}

user.setPassword(passwordEncoder.encode(request.getPassword()));
```

[Open `UserServiceImpl.java:31`](../../src/main/java/com/example/demo/service/UserServiceImpl.java) ·
[Open `UserServiceImpl.java:59`](../../src/main/java/com/example/demo/service/UserServiceImpl.java)

`passwordEncoder` is declared as `PasswordEncoder`, but the object is
`BCryptPasswordEncoder`. A test could inject a different implementation without
changing the service.

The same idea appears in every controller method that accepts the security
principal:

```java
@PostMapping
public ResponseEntity<PostResponse> createPost(@Valid @RequestBody PostRequest request,
                                               Authentication authentication) {
    Post post = postService.create(request, authentication.getName());
    ...
}
```

[Open `PostController.java:96`](../../src/main/java/com/example/demo/controller/PostController.java)

The parameter type is the `Authentication` interface; the runtime object is a
`UsernamePasswordAuthenticationToken` produced by HTTP Basic authentication.
The controller calls `getName()` without knowing which implementation it holds.

## Composition

The application prefers composition over deep inheritance:

```text
PostController
  └── PostService  ──> PostServiceImpl
                          ├── PostRepository
                          ├── TagRepository
                          └── UserRepository

CommentController
  └── CommentService ──> CommentServiceImpl
                          ├── CommentRepository
                          ├── PostRepository
                          └── UserRepository
```

`DataInitializer` composes the same way: it calls `UserService`, `PostService`,
and `CommentService` for the seeding work and uses `UserRepository` only for an
idempotent `count()` check.

Each object delegates a focused job. The entity graph is composition too: a
`Post` has comments and tags; it is not a subclass of them.

## SOLID in this codebase

| Principle | Reading |
| --- | --- |
| Single responsibility | Controller handles HTTP and DTO mapping; service handles use cases and transactions; repository handles persistence |
| Open/closed | New service implementations can be added behind the interfaces |
| Liskov substitution | `PostServiceImpl` can be used anywhere `PostService` is expected |
| Interface segregation | Small service contracts: `CommentService` has two methods, each a complete use case |
| Dependency inversion | Controllers and services depend on interfaces, not concrete collaborators |

## Inheritance vs composition

- Use inheritance when the child **is a** specialized parent and shares its
  state (`Post` is a `BaseEntity`).
- Use composition when the object **has a** collaborator (`PostController` has a
  `PostService`).
- Do not extend a class just to reuse a method; inject the class instead.
- Prefer `final` fields and constructor injection so the composition graph is
  fixed at construction time.

## Where to look

| Concept | File |
| --- | --- |
| Abstract mapped superclass | `src/main/java/com/example/demo/entity/BaseEntity.java` |
| Service contract | `src/main/java/com/example/demo/service/PostService.java` |
| Service implementation | `src/main/java/com/example/demo/service/PostServiceImpl.java` |
| Interface injection | `src/main/java/com/example/demo/controller/PostController.java` |
| Repository contract | `src/main/java/com/example/demo/repository/PostRepository.java` |
| Immutable response record | `src/main/java/com/example/demo/dto/PostResponse.java` |
| Request DTO with validation | `src/main/java/com/example/demo/dto/PostRequest.java` |
| Exception hierarchy | `src/main/java/com/example/demo/service/PostNotFoundException.java` |
| Interface implementation in security | `src/main/java/com/example/demo/auth/CustomUserDetailsService.java` |
| Relationship invariants | `src/main/java/com/example/demo/entity/Post.java` |

## 60-second self-check

1. Why is `BaseEntity` abstract, and why is it not an `@Entity`?
2. Why do controllers depend on `PostService` instead of `PostServiceImpl`?
3. Give one example of polymorphism in the security layer.
4. When would you choose an abstract class over an interface?
5. Which project classes use composition rather than inheritance?
6. Where is the dependency-inversion principle visible in the constructor of a
   controller?
7. What do the response records guarantee that an entity does not?
8. Which exceptions map to 404, and which map to 403?
