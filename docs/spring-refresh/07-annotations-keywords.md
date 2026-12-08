---
title: "Annotations and Keywords"
subtitle: "Short-term refresh · 7 of 7 · Project-based notes"
---

A one-page-per-topic lookup for the annotations and vocabulary used in the
project. The right column points at a real usage; "not used" entries are common
annotations worth recognizing when you read other code.

## Spring Boot and core

| Annotation | Purpose | In this project |
| --- | --- | --- |
| `@SpringBootApplication` | Entry-point configuration + auto-config + component scan | `DemoApplication.java:9` |
| `@Configuration` | Declares `@Bean` methods | `SecurityConfig.java:23`, `DataInitializer.java:19` |
| `@Bean` | Registers a method result as a bean | `SecurityConfig.java:36` |
| `@Component` | Generic component | Not used directly; specialized stereotypes are |
| `@Service` | Service-layer component | `PostServiceImpl.java:25`, `UserServiceImpl.java:19` |
| `@Repository` | Persistence component | `PostRepository.java:19` |
| `@RestController` | Controller whose return value is serialized as the response body | `PostController.java:40`, `AuthController.java:23` |
| `@Controller` | MVC controller that returns a view name | Not used; this project has no server-rendered views |
| `@RestControllerAdvice` | Global advice for REST controllers | `ApiExceptionHandler.java:19` |
| `@Autowired` | Injects a dependency | Not used in main code; constructor injection is used. Tests use field injection (`PostApiTest.java:41`) |
| `@Qualifier` | Selects a bean by name | Not used |
| `@Primary` | Default bean when several match | Not used |
| `@Profile` | Activates a bean only for a profile | Not used; tests use `@ActiveProfiles` |
| `@Value` | Injects a single property | Not used; YAML placeholders are used |
| `@ConfigurationProperties` | Binds a property group to an object | Not used |
| `@ComponentScan` | Sets the scanned packages | Implied by `@SpringBootApplication` |
| `@EnableAutoConfiguration` | Enables Boot auto-configuration | Implied by `@SpringBootApplication` |

[Open `DemoApplication.java:9`](../../src/main/java/com/example/demo/DemoApplication.java) ·
[Open `SecurityConfig.java:23`](../../src/main/java/com/example/demo/config/SecurityConfig.java)

## REST and web

| Annotation | Purpose | In this project |
| --- | --- | --- |
| `@RequestMapping` | Maps a path/method at class or method level | `PostController.java:41` (class-level prefix) |
| `@GetMapping` | Maps GET | `PostController.java:61` |
| `@PostMapping` | Maps POST | `PostController.java:95` |
| `@PutMapping` | Maps PUT | `PostController.java:116` |
| `@PatchMapping` | Maps PATCH | Not used |
| `@DeleteMapping` | Maps DELETE | `PostController.java:131` |
| `@PathVariable` | Binds a path segment | `PostController.java:81` |
| `@RequestParam` | Binds a query parameter | `PostController.java:62` |
| `@RequestBody` | Binds the request body, usually JSON | `PostController.java:96` |
| `@ResponseBody` | Writes the return value to the response | Not used directly; implied by `@RestController` |
| `@ModelAttribute` | Binds form data or adds a model attribute | Not used; the API does not bind HTML forms |
| `@Valid` | Runs Bean Validation on the argument | `PostController.java:96` |
| `@ExceptionHandler` | Handles an exception in a controller or advice | `ApiExceptionHandler.java:28` |
| `@ResponseStatus` | Sets the HTTP status for a method or exception | `PostNotFoundException.java:9` |

`@RestController` is `@Controller` plus `@ResponseBody`: the return value is
serialized by Jackson into the response body. `@Controller` alone is the variant
used by server-rendered applications; this project does not use it.

[Open `PostController.java:40`](../../src/main/java/com/example/demo/controller/PostController.java)

```java
@RestController
@RequestMapping("/api/posts")
class PostController {

    @GetMapping("/{id}")
    PostResponse getPost(@PathVariable("id") Long id) { ... }

    @PostMapping
    ResponseEntity<PostResponse> createPost(@Valid @RequestBody PostRequest request) { ... }
}
```

## Service layer

`PostService` is the contract; `PostServiceImpl` is the `@Service` bean that
implements it using repositories. Controllers inject the interface, so the web
layer stays independent of the persistence implementation, and `@Transactional`
lives on the implementation methods rather than on the contract.

[Open `PostService.java:16`](../../src/main/java/com/example/demo/service/PostService.java) ·
[Open `PostServiceImpl.java:25`](../../src/main/java/com/example/demo/service/PostServiceImpl.java)

## Validation and DTOs

| Annotation | Purpose | In this project |
| --- | --- | --- |
| `@NotBlank` | Non-null, non-empty, non-whitespace string | `PostRequest.java:11` |
| `@Size` | Min/max length or collection size | `PostRequest.java:12` |
| `@Email` | Email shape | `RegisterRequest.java:19` |
| `@Pattern` | Regular-expression match | `RegisterRequest.java:15` |
| `@NotNull` | Non-null value | Not used |
| `@NotEmpty` | Non-null, non-empty string/collection | Not used |
| `@Min` / `@Max` | Numeric bounds | Not used |
| `@Positive` | Strictly positive number | Not used |
| `@Past` / `@Future` | Date bounds | Not used |
| `@Validated` | Class-level validation groups | Not used |

Request DTOs are mutable classes with getters and setters because Jackson binds
the JSON body into them and validation reads their fields (`PostRequest.java:9`).
Response DTOs are records: immutable, concise, and serialized by Jackson without
extra mapping code (`PostResponse.java:17`, `UserResponse.java:15`).

[Open `PostResponse.java:17`](../../src/main/java/com/example/demo/dto/PostResponse.java)

## JPA and persistence

| Annotation | Purpose | In this project |
| --- | --- | --- |
| `@Entity` | Maps a class to a table | `Post.java:25` |
| `@Table` | Sets the table name | `Post.java:26` |
| `@Id` | Primary key | `BaseEntity.java:23` |
| `@GeneratedValue` | Generated key strategy | `BaseEntity.java:24` |
| `@Column` | Column name, length, nullability | `Post.java:29` |
| `@MappedSuperclass` | Shares fields with subclasses, no table | `BaseEntity.java:20` |
| `@PrePersist` | Callback before insert | `BaseEntity.java:36` |
| `@OneToOne` | One-to-one association | `User.java:33` (profile) |
| `@OneToMany` | One-to-many association | `Post.java:39` (comments), `User.java:37` (posts) |
| `@ManyToOne` | Many-to-one association | `Post.java:35` (author), `Comment.java:22` (post) |
| `@ManyToMany` | Many-to-many association | `Post.java:43`, `Tag.java:34` (inverse side) |
| `@JoinColumn` | Foreign-key column | `User.java:34`, `Post.java:36` |
| `@JoinTable` | Join table for many-to-many | `Post.java:44` (`post_tags`) |
| `@OrderBy` | Collection order | `Post.java:40` |
| `@EntityGraph` | Fetch plan for associations | `PostRepository.java:37` |
| `@Query` | JPQL/native query | `PostRepository.java:28` |
| `@Param` | Named-query parameter | `PostRepository.java:39` |
| `@Transactional` | Transaction boundary | `PostServiceImpl.java:49` |
| `@Enumerated` | Persists an enum | Not used |
| `@Embedded` / `@Embeddable` | Value object columns | Not used |
| `@Version` | Optimistic locking | Not used |
| `@Modifying` | Bulk update/delete query | Not used |

`Post` owns both associations: it holds the `author_id` foreign key and the
`post_tags` join table. `Tag` is the inverse side and uses
`@ManyToMany(mappedBy = "tags")`, so only changes to `Post.tags` affect the
database.

[Open `Post.java:25`](../../src/main/java/com/example/demo/entity/Post.java) ·
[Open `PostRepository.java:37`](../../src/main/java/com/example/demo/repository/PostRepository.java)

## Spring Security

| Annotation | Purpose | In this project |
| --- | --- | --- |
| `@EnableWebSecurity` | Enables the security filter chain configuration | `SecurityConfig.java:24` |
| `@EnableMethodSecurity` | Enables `@PreAuthorize` and friends | Not used |
| `@PreAuthorize` | Method-level authorization before invocation | Not used |
| `@PostAuthorize` | Authorization after invocation | Not used |
| `@Secured` | Role-based method security | Not used |
| `@RolesAllowed` | Jakarta role annotation | Not used |
| `@WithMockUser` | Fake authenticated user in tests | Not used; tests send `httpBasic(...)` (`PostApiTest.java:68`) |

[Open `SecurityConfig.java:24`](../../src/main/java/com/example/demo/config/SecurityConfig.java)

## Testing

| Annotation | Purpose | In this project |
| --- | --- | --- |
| `@SpringBootTest` | Starts the full application context | `DemoApplicationTests.java:10`, `PostApiTest.java:32` |
| `@AutoConfigureMockMvc` | Configures MockMvc for the context | `PostApiTest.java:33` |
| `@DataJpaTest` | JPA slice with an embedded database | `RelationshipMappingTest.java:19` |
| `@ActiveProfiles` | Activates a configuration profile | `PostApiTest.java:34` |
| `@Test` | JUnit 5 test method | `DemoApplicationTests.java:17` |
| `@Transactional` (test) | Rolls each test back | `PostApiTest.java:35` |
| `@BeforeEach` / `@AfterEach` | Per-test setup/teardown | Not used |
| `@WebMvcTest` | MVC slice without the full context | Not used |
| `@MockitoBean` | Replaces a bean with a Mockito mock | Not used |

[Open `PostApiTest.java:32`](../../src/test/java/com/example/demo/controller/PostApiTest.java)

## Keyword glossary

| Keyword | One-line meaning |
| --- | --- |
| IoC | Inversion of control: the container creates and wires objects |
| DI | Dependency injection: dependencies are passed in, not constructed inside |
| Bean | An object managed by the Spring container |
| Application context | The container that holds the beans |
| Component scan | Finding beans by package |
| Auto-configuration | Boot configures libraries based on the classpath |
| Starter | A dependency bundle for a capability |
| Embedded server | Tomcat runs inside the application process |
| Profile | A named set of configuration values |
| DispatcherServlet | Front controller for Spring MVC |
| Handler mapping | Chooses the controller method for a request |
| DTO | Data transfer object; the API's request/response shape |
| JSON | Text format of objects, arrays, and scalar values used by the API |
| Jackson | Library that converts between Java objects and JSON |
| Serialization | Java object → JSON in the response body |
| Deserialization | JSON request body → Java request DTO |
| Entity | Persistent domain object mapped to a table |
| Repository | Persistence abstraction over a database |
| Persistence context | Hibernate's first-level cache of managed entities |
| Dirty checking | Hibernate detects changed entity fields and writes an update |
| Owning side | The side that stores the foreign key or join row |
| Cascade | Persistence operations propagate to associations |
| Orphan removal | Removing a child from the parent collection deletes it |
| N+1 | One query for a list plus one per element |
| Entity graph | A fetch plan that loads selected associations in one query |
| JPQL | Object-oriented query language over entities |
| Transaction | A unit of work that commits or rolls back atomically |
| Ownership | Application rule that only the author may modify a resource |
| Proxy | A wrapper that adds behavior such as transactions or security |
| Filter chain | Ordered servlet filters that process a request |
| Stateless | The server keeps no session; every request carries credentials |
| HTTP Basic | `Authorization: Basic base64(username:password)` on each request |
| Principal | The currently authenticated user |
| Authority | A permission string such as `ROLE_USER` |
| CSRF | Cross-site request forgery; irrelevant here because no cookie session exists |
| BCrypt | Adaptive, salted password hash |
| SPA | Single-page app: one HTML document repainted by JavaScript |
| fetch | Browser API that sends HTTP requests and returns a promise |
| 401 Unauthorized | Missing or invalid credentials |
| 403 Forbidden | Authenticated but not allowed, such as editing another author's post |
| 404 Not Found | The requested resource does not exist |
| Lazy loading | An association loads only when first accessed |

## Boot 4 and Security 7 notes for this project

- This project uses `spring-boot-starter-webmvc` (the Boot 4 web starter name in
  `pom.xml`), not the older `spring-boot-starter-web`.
- Test starters are split by slice: `spring-boot-starter-webmvc-test`,
  `spring-boot-starter-data-jpa-test`, and `spring-boot-starter-security-test`.
- `@AutoConfigureMockMvc` is imported from
  `org.springframework.boot.webmvc.test.autoconfigure`.
- `@DataJpaTest` is imported from
  `org.springframework.boot.data.jpa.test.autoconfigure`.
- Spring Security 7 uses the lambda DSL: `authorizeHttpRequests`,
  `httpBasic`, `sessionManagement`, and `csrf`. `WebSecurityConfigurerAdapter`,
  `antMatchers`, `authorizeRequests`, and `.and()` are not used.
- The config declares one `SecurityFilterChain`: the static frontend, `/error`,
  and `POST /api/auth/register` are public; every other request needs HTTP Basic
  credentials. Sessions are `STATELESS` and CSRF is disabled because no session
  cookie is used.
- Responses are produced by `@RestController` plus Jackson; no server-side
  rendering is involved.

## Last-minute checklist

1. Can you explain the difference between `@Component`, `@Service`,
   `@Repository`, and `@RestController`, and when `@Controller` would be used?
2. Can you name the annotation that makes a class a JPA entity and the one that
   marks its primary key?
3. Do you know the owning side of the `Post` - `Tag` relationship?
4. Can you explain why `@Transactional` is on the service, not the controller?
5. Can you trace HTTP Basic authentication from the `Authorization` header
   through `CustomUserDetailsService` and BCrypt without a session?
6. Can you name the status codes for create, delete, validation failure,
   unauthenticated, forbidden, and missing resources?
7. Why must repositories fetch associations the DTO needs when
   `open-in-view: false`?
8. Why are response DTOs records while request DTOs are classes?
