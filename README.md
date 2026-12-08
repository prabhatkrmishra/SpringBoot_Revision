# Spring Boot JPA Relationships Demo

A small blog backend: a JSON REST API plus a framework-free SPA served from
`src/main/resources/static`. It demonstrates JPA relationships, DTO boundaries,
stateless HTTP Basic security, and OOP design on Spring Boot and MySQL.

## Tech stack

| Technology | Version / role |
| --- | --- |
| Java | 25 |
| Spring Boot | 4.2.0 |
| Spring Security | 7.2 (HTTP Basic, BCrypt) |
| Spring Data JPA / Hibernate | Entities, repositories, JPQL, entity graphs |
| MySQL | 8.4 via `compose.yaml` |
| H2 | In-memory database for tests |
| Maven | Maven Wrapper (`./mvnw`) |
| Frontend | Static HTML, CSS, and vanilla JavaScript |

## What it demonstrates

- **Post CRUD and comment create/delete** over JSON, with tag filtering and
  `Location` headers on post creates.
- **Stateless HTTP Basic authentication** backed by BCrypt hashes and a custom
  `UserDetailsService`.
- **Ownership rules**: only a post's author can update or delete it; only a
  comment's author can delete the comment.
- **JPA relationship types**: one-to-one, one-to-many, many-to-one, and
  many-to-many, mapped on real entities.
- **DTO mapping**: response records, never entities, with validation errors as
  `400`, duplicates as `409`, and missing resources as `404`.
- **OOP structure**: service interfaces, an abstract mapped superclass, domain
  exceptions, and constructor injection.
- **A static SPA** for login, registration, the feed, tag filters, post detail,
  create/edit/delete, comments, and profile editing.

## Quick start

Requirements: JDK 25 and Docker Compose.

```bash
docker compose up -d --wait
./mvnw spring-boot:run
```

Open <http://localhost:8080> and sign in with `demo` / `password`.
`DataInitializer` creates that account and two seed posts only when the `users`
table is empty; remove the Compose volume to reset.

Compose exposes MySQL on host port `3307` (database `spring_demo`, user
`demo` / `demo`). Override with `DB_URL`, `DB_USERNAME`, and `DB_PASSWORD`; see
[`compose.yaml`](compose.yaml) and [`application.yaml`](src/main/resources/application.yaml).

Tests: `./mvnw test` (H2 profile, no MySQL needed).

## Project layout

| Path | Contents |
| --- | --- |
| [`com.example.demo`](src/main/java/com/example/demo) | `DemoApplication` entry point |
| [`auth`](src/main/java/com/example/demo/auth) / [`config`](src/main/java/com/example/demo/config) | `CustomUserDetailsService`, `SecurityConfig`, `DataInitializer` |
| [`controller`](src/main/java/com/example/demo/controller) | REST controllers, plus `api/ApiExceptionHandler` |
| [`dto`](src/main/java/com/example/demo/dto) | Request classes and response records |
| [`entity`](src/main/java/com/example/demo/entity) | `BaseEntity`, `User`, `Profile`, `Post`, `Comment`, `Tag` |
| [`repository`](src/main/java/com/example/demo/repository) | Spring Data JPA interfaces |
| [`service`](src/main/java/com/example/demo/service) | Service contracts, `*ServiceImpl` classes, domain exceptions |
| [`static`](src/main/resources/static) | `index.html`, `css/style.css`, `js/app.js` |
| [`docs/spring-refresh`](docs/spring-refresh) | Revision sheets and build script |

## API reference

All routes return JSON. `Auth: Basic` means HTTP Basic credentials are required;
the demo credentials are `demo` / `password`. Static files and registration are
public.

### Auth

| Method | Path | Auth | Success | Errors |
| --- | --- | --- | --- | --- |
| POST | `/api/auth/register` | Public | `201` created user | `400` validation, `409` duplicate username/email |
| GET | `/api/auth/me` | Basic | `200` current user | `401` |

### Profile

| Method | Path | Auth | Success | Errors |
| --- | --- | --- | --- | --- |
| GET | `/api/profile` | Basic | `200` user and profile | `401` |
| PUT | `/api/profile` | Basic | `200` updated user | `400` validation, `401` |

### Posts

| Method | Path | Auth | Success | Errors |
| --- | --- | --- | --- | --- |
| GET | `/api/posts?tag={tag}` | Basic | `200` summaries, newest first | `401` |
| GET | `/api/posts/{id}` | Basic | `200` post with comments | `401`, `404` |
| POST | `/api/posts` | Basic | `201` post + `Location` | `400` validation/tag, `401` |
| PUT | `/api/posts/{id}` | Basic | `200` updated post | `400`, `401`, `403` non-author, `404` |
| DELETE | `/api/posts/{id}` | Basic | `204` | `401`, `403` non-author, `404` |

`tag` is optional and matches case-insensitively. A write body is
`{"title", "content", "tags"}`, where `tags` is one comma-separated string. The
feed summary is `{"id", "title", "author", "createdAt", "tags"}`; the detail adds
`content` and `comments`.

### Comments

| Method | Path | Auth | Success | Errors |
| --- | --- | --- | --- | --- |
| POST | `/api/posts/{postId}/comments` | Basic | `201` comment + `Location` | `400`, `401`, `404` missing post |
| DELETE | `/api/posts/{postId}/comments/{commentId}` | Basic | `204` | `401`, `403` non-author, `404` |

A comment body is `{"content"}`. Deleting also verifies that the comment belongs
to the `postId` in the path; a mismatch returns `404`.

### Example payloads

Create a post with `{"title": "Hello", "content": "Body", "tags": "spring, api"}`.
The `201` response is:

```json
{"id": 3, "title": "Hello", "content": "Body", "author": "demo",
 "createdAt": "2026-12-08T10:15:30.123", "tags": ["api", "spring"], "comments": []}
```

Add a comment with `{"content": "Nice post."}`. The `201` response is:

```json
{"id": 1, "content": "Nice post.", "author": "demo", "createdAt": "2026-12-08T10:16:02.456"}
```

Validation failures return field-to-message objects such as
`{"title":"Title is required."}`; duplicate registration returns `409` with
`{"username":"Username is already taken."}` or
`{"email":"Email is already registered."}`.

### curl examples

```bash
# List posts
curl -u demo:password http://localhost:8080/api/posts

# Create a post (expect 201 and a Location header)
curl -i -u demo:password -X POST http://localhost:8080/api/posts \
  -H "Content-Type: application/json" \
  -d '{"title":"Hello","content":"Body","tags":"spring, api"}'
```

## Security

[`SecurityConfig`](src/main/java/com/example/demo/config/SecurityConfig.java) has
one `SecurityFilterChain`. Public paths are `/`, `/index.html`, `/favicon.ico`,
`/css/**`, `/js/**`, `/error`, and `POST /api/auth/register`; everything else,
including reads, requires HTTP Basic. Sessions are `STATELESS`, so the server
creates no cookie, and CSRF is disabled because there is no cookie session to
ride (adding cookie auth would require re-enabling it). Passwords are BCrypt
hashes, loaded by `CustomUserDetailsService` for Spring Security to compare.

Ownership is enforced in the service layer (`PostServiceImpl.requireAuthor` and
`CommentServiceImpl.deleteComment`), not only in the UI.

## Design notes

| Concept | Where it appears |
| --- | --- |
| Abstraction | `UserService`, `PostService`, and `CommentService` are interfaces; controllers depend on them. `JpaRepository` and `UserDetailsService` do the same for persistence and security. |
| Inheritance | `BaseEntity` is an abstract `@MappedSuperclass` supplying `id` and `createdAt` to `User`, `Post`, and `Comment`. Domain exceptions extend `RuntimeException`. |
| Encapsulation | Entity fields are private; `User.addPost`, `Post.addComment`, `Post.removeComment`, and `Post.addTag` keep both sides of an association in sync. |
| Polymorphism | Spring injects `BCryptPasswordEncoder` as `PasswordEncoder`, `CustomUserDetailsService` as `UserDetailsService`, and generated repository proxies. |
| Composition | Controllers compose services, services compose repositories, and `Post` composes its comments and tags. |

`PostResponse`, `PostSummaryResponse`, and `CommentResponse` are records; request
DTOs such as `PostRequest` and `RegisterRequest` are mutable classes for Jackson
and validation. Entities are never returned directly, keeping lazy associations
and password hashes out of JSON.

Each service has one `*ServiceImpl`, but the interface remains a contract and
test seam. `Profile` and `Tag` define their own `@Id`, since they do not need the
shared timestamp.

## Tests

The suite has 24 tests on the `test` profile (H2, so no MySQL needed).

| Test class | Tests | Focus |
| --- | --- | --- |
| `AuthApiTest` | 6 | Public static files, protected API, registration, duplicates, validation, current user, profile update |
| `PostApiTest` | 11 | Basic auth, feed, tag filter, detail, `404`, create/`Location`, validation, tag length, update, ownership, delete |
| `CommentApiTest` | 4 | Create, missing post, author delete, non-author delete |
| `RelationshipMappingTest` | 2 | One-to-one profile and the post graph of author, comments, tags |
| `DemoApplicationTests` | 1 | Application context loads |

API tests use `@SpringBootTest` with `MockMvc`; mapping tests use `@DataJpaTest`.
H2 is configured in
[`application-test.yaml`](src/test/resources/application-test.yaml). The static
frontend is implemented but has no browser test suite; coverage is at the HTTP
and persistence layers.

## Revision sheets

Short project-based notes in [`docs/spring-refresh`](docs/spring-refresh):

| PDF | Topic |
| --- | --- |
| [`01-spring-boot-core.pdf`](docs/spring-refresh/01-spring-boot-core.pdf) | Boot startup, starters, DI/IoC, beans, configuration, MVC flow |
| [`02-jpa-mysql.pdf`](docs/spring-refresh/02-jpa-mysql.pdf) | Entities, relationships, repositories, JPQL, transactions, MySQL/H2 |
| [`03-spring-security.pdf`](docs/spring-refresh/03-spring-security.pdf) | Filter chain, authentication, BCrypt, `UserDetailsService`, CSRF |
| [`04-rest-controllers-and-frontend.pdf`](docs/spring-refresh/04-rest-controllers-and-frontend.pdf) | REST controllers, DTOs/JSON, static HTML/CSS/JS |
| [`05-crud-http-apis.pdf`](docs/spring-refresh/05-crud-http-apis.pdf) | CRUD matrix, HTTP methods, examples, status codes |
| [`06-oop-design.pdf`](docs/spring-refresh/06-oop-design.pdf) | Encapsulation, abstraction, inheritance, polymorphism, interfaces |
| [`07-annotations-keywords.pdf`](docs/spring-refresh/07-annotations-keywords.pdf) | Annotation cheat sheet and keyword glossary |

See the [revision-sheet README](docs/spring-refresh/README.md) for the full list,
and rebuild with `./docs/spring-refresh/build.sh`.

## Limitations

- **Basic credentials in `sessionStorage` are demo-only.** The browser keeps the
  Base64 `username:password` token for the tab and replays it on each request.
  Base64 is not encryption; production needs HTTPS plus short-lived tokens or
  secure, HttpOnly cookies.
- **No pagination.** The feed returns every post; a larger data set needs paging.
- **No refresh tokens or revocation.** Credentials do not expire server-side;
  logout only clears the token in the browser.
- **`ddl-auto: update` is demo-only.** Hibernate manages the schema at startup;
  production should use migrations.
- **Seed data and Compose credentials are local-only.** Change them before
  exposing the application.
