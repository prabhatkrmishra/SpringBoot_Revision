---
title: "Spring Boot Core"
subtitle: "Short-term refresh · 1 of 7 · Project-based notes"
---

This sheet is the fast path through Spring Boot itself: how the application
starts, how beans are wired, and how an HTTP request reaches a controller. The
project is a JSON API with one static frontend, so the request path ends in
Jackson serialization.

## Boot in one picture

| Concern | What Boot does | In this project |
| --- | --- | --- |
| Build | Manages dependency versions through the parent POM | `pom.xml` uses `spring-boot-starter-parent` 4.2.0 |
| Dependencies | Groups common libraries into starters | `spring-boot-starter-webmvc`, `-data-jpa`, `-security`, `-validation` |
| Server | Embeds Tomcat and starts it from `main` | `DemoApplication.java:18` |
| Configuration | Reads `application.yaml`, environment variables, and profiles | `application.yaml` |
| Wiring | Creates and injects beans found by component scan | Controllers, services, repositories, security |
| Testing | Provides test slices and an embedded database option | `src/test/resources/application-test.yaml` |

A starter is a dependency bundle: adding one puts a capability and its consistent
library versions on the classpath.

The build contains only the web, JPA, security, and validation starters (plus
their test slices). Every controller returns JSON, and static files under
`src/main/resources/static/` are served as-is.

## Startup path

1. `main` calls `SpringApplication.run(...)`.
2. Boot creates the `ApplicationContext`.
3. Component scanning starts in `com.example.demo` and finds every
   `@RestController`, `@Service`, `@Repository`, and `@Configuration` below it.
4. Auto-configuration adds Tomcat, the datasource, JPA/Hibernate, Spring
   Security, and static-resource handling because their starters are on the
   classpath.
5. Singletons are created and constructor-injected.
6. `CommandLineRunner` beans run after the context is ready; `DataInitializer`
   seeds the demo data only when the users table is empty.
7. Tomcat accepts requests on port 8080.

```java
@SpringBootApplication
public class DemoApplication {
    public static void main(String[] args) {
        SpringApplication.run(DemoApplication.class, args);
    }
}
```

[Open `DemoApplication.java:9`](../../src/main/java/com/example/demo/DemoApplication.java)

`@SpringBootApplication` is a meta-annotation that combines
`@Configuration`, `@EnableAutoConfiguration`, and `@ComponentScan`. That is why
one annotation is enough at the entry point. Auto-configuration is conditional:
Boot inspects the classpath and supplies a default bean only when the
application has not defined its own.

## Dependency injection and beans

The container owns object creation and wiring. That is inversion of control
(IoC); dependency injection (DI) is the mechanism: a class declares what it
needs through its constructor, and Spring supplies the matching beans.

```java
@RestController
@RequestMapping("/api/posts")
public class PostController {

    private final PostService postService;

    public PostController(PostService postService) {
        this.postService = postService;
    }
}
```

[Open `PostController.java:51`](../../src/main/java/com/example/demo/controller/PostController.java)

With a single constructor, `@Autowired` is optional. The dependency is `final`,
so the object cannot be created without it and the field cannot be reassigned.
Controllers depend on the `PostService` interface, not on `PostServiceImpl`, so
the web layer stays independent of the persistence implementation.

| Stereotype | Meaning | Project example |
| --- | --- | --- |
| `@Component` | Generic Spring-managed bean | Not used directly; the specialized annotations below are |
| `@RestController` | Controller whose return value is the response body | `PostController.java:40` (JSON under `/api/posts`) |
| `@Controller` | MVC controller that returns a view name | Not used; there are no server-rendered views |
| `@Service` | Business/service bean | `PostServiceImpl.java:25`, `UserServiceImpl.java:19` |
| `@Repository` | Persistence bean; also enables exception translation | `PostRepository.java:19` |
| `@Configuration` | Class that defines beans | `SecurityConfig.java:23`, `DataInitializer.java:19` |
| `@Bean` | Method whose return value is a bean | `SecurityConfig.java:36`, `DataInitializer.java:31` |
| `@Entity` | Persistent domain class mapped to a table | `Post.java:25` |
| `@RestControllerAdvice` | Global exception handling for REST controllers | `ApiExceptionHandler.java:19` |

Bean scopes: **singleton** is the default, which is why services must not keep
per-request state in fields. `prototype`, `request`, and `session` exist but are
not needed for a stateless API; a request must carry everything the server needs.

Spring often injects a **proxy** rather than the raw object:

- `@Transactional` services are wrapped so the transaction starts and commits
  around the method call.
- Repository interfaces are implemented by Spring Data at runtime.
- Security and MVC infrastructure use their own proxies and filters.

## Configuration

```yaml
spring:
  datasource:
    url: ${DB_URL:jdbc:mysql://localhost:3307/spring_demo...}
    username: ${DB_USERNAME:demo}
    password: ${DB_PASSWORD:demo}
  jpa:
    hibernate:
      ddl-auto: update
    open-in-view: false
server:
  port: 8080
```

[Open `application.yaml:1`](../../src/main/resources/application.yaml)

`${DB_URL:default}` means "use the `DB_URL` environment variable, otherwise use
the default". This keeps credentials out of the source while allowing a local
default.

`open-in-view: false` disables the Open EntityManager in View interceptor:
controllers map entities to DTOs after the transaction closes, so repositories
must fetch the associations the DTO needs. That is why `PostRepository` declares
entity graphs for the author, tags, and comments it returns rather than relying
on lazy loading in the web layer.

Profiles switch whole configuration files. Tests use the `test` profile:

```yaml
spring:
  datasource:
    url: "jdbc:h2:mem:demo;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1"
    driver-class-name: org.h2.Driver
  jpa:
    hibernate:
      ddl-auto: create-drop
    open-in-view: false
```

[Open `application-test.yaml:1`](../../src/test/resources/application-test.yaml)

H2 is a test-scoped dependency in `pom.xml`; the runtime database is MySQL 8.4
from `compose.yaml`. The profile is activated with `@ActiveProfiles("test")` on
the test classes. External configuration wins over packaged defaults:
command-line arguments and environment variables override `application.yaml`.

## Request path through the API

```text
Browser (static frontend)
  → GET /                       static/index.html, permitted by the filter chain
  → app.js apiFetch()           fetch("/api/posts") with an Authorization header
  → SecurityFilterChain        HTTP Basic, STATELESS, CSRF disabled
  → DispatcherServlet
  → HandlerMapping             (@GetMapping/@PostMapping matches the request)
  → @RestController            PostController method
  → Service                    (@Transactional boundary)
  → Repository                 (Spring Data proxy)
  → Hibernate / JDBC           (MySQL; H2 under the test profile)
  ← entities with fetched associations
  → DTO record                 (mapped after the transaction closes)
  → Jackson                    (record → JSON)
  ← 200 application/json
```

The frontend is a small SPA: `index.html` loads `js/app.js`, which calls the API
with `fetch` and repaints the page from the returned JSON. For writes, Jackson
deserializes the request body into a request DTO and Bean Validation runs before
the controller method. For reads, the controller maps entities to response
records such as `PostResponse`; Jackson then writes those records as JSON.

[Open `index.html:9`](../../src/main/resources/static/index.html) ·
[Open `app.js:220`](../../src/main/resources/static/js/app.js) ·
[Open `PostResponse.java:17`](../../src/main/java/com/example/demo/dto/PostResponse.java)

There is one `SecurityFilterChain`. It permits the static frontend, `/error`,
and registration, then requires authentication for every other request. API
clients send `Authorization: Basic base64(username:password)` on every call;
the server creates no session and no cookie, so CSRF protection is disabled.
The filters run **before** `DispatcherServlet`, which is why an anonymous
`GET /api/posts` gets `401 Unauthorized` before any controller runs.

[Open `SecurityConfig.java:54`](../../src/main/java/com/example/demo/config/SecurityConfig.java)

## Core annotations in this project

| Annotation | One-line meaning | Where |
| --- | --- | --- |
| `@SpringBootApplication` | Entry-point configuration + auto-config + scan | `DemoApplication.java:9` |
| `@Configuration` | Declares bean methods | `SecurityConfig.java:23`, `DataInitializer.java:19` |
| `@Bean` | Registers the method result as a bean | `SecurityConfig.java:36` |
| `@Service` | Service-layer component | `PostServiceImpl.java:25` |
| `@Repository` | Persistence component | `PostRepository.java:19` |
| `@RestController` | JSON controller; return value is the body | `PostController.java:40` |
| `@RestControllerAdvice` | Global exception handling for REST controllers | `ApiExceptionHandler.java:19` |
| `@Transactional` | Transaction boundary on a service method | `PostServiceImpl.java:49` |
| `@Entity` | JPA entity mapped to a table | `Post.java:25` |
| `@EntityGraph` | Fetch plan for associations a DTO needs | `PostRepository.java:27` |
| `@Override` | Compiler-checked interface implementation | `CustomUserDetailsService.java:39` |

## Commands worth memorizing

```bash
./mvnw spring-boot:run          # run with the dev classpath
./mvnw test                     # unit + slice + context tests
./mvnw clean package            # build the executable jar
java -jar target/demo-0.0.1-SNAPSHOT.jar
docker compose up -d --wait     # start MySQL and wait for health
```

## Common traps

- Putting a class outside `com.example.demo` means component scan will not find
  it unless the scan base package is changed.
- `open-in-view: false` means the persistence context is closed after the
  service transaction. A controller that touches an unfetched lazy association
  throws `LazyInitializationException`; add the association to the repository's
  `@EntityGraph`.
- Returning an entity directly leaks lazy fields and can expose password hashes
  or a serialization cycle. This project always maps to a response record.
- `ddl-auto: update` is a demo convenience. Production schemas belong in
  migrations.
- Field injection (`@Autowired` on a field) works, but constructor injection
  makes dependencies explicit and testable. This project uses constructors.
- A `@Transactional` method called from inside the same class bypasses the
  proxy. Keep public transactional methods at the service boundary.
- CSRF is disabled because this API is stateless and sends credentials on every
  request. Do not copy that setting to an application that keeps a session
  cookie.

## 60-second self-check

1. What three annotations make up `@SpringBootApplication`?
2. How is `index.html` served, and what does the browser call instead of a
   server-rendered page?
3. Why does `PostController` not need `@Autowired` on its constructor?
4. How does the single security filter chain protect `/api/**`, and why does it
   disable sessions and CSRF?
5. Trace `GET /api/posts/{id}` from `index.html` to JSON. Which layer opens the
   transaction, and which layer maps entities to DTOs?
6. What happens with `open-in-view: false` if the repository does not fetch an
   association the DTO needs?
7. Which annotation handles validation errors globally, and which one sets the
   status on a custom exception?
8. Where does the H2 test profile live, and how is it activated?
