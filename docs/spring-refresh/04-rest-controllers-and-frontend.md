---
title: "REST Controllers and the Static Frontend"
subtitle: "Short-term refresh · 4 of 7 · Project-based notes"
---

The project is REST-only. Four `@RestController` classes expose JSON under
`/api/**`, and a static single-page frontend in `src/main/resources/static`
consumes it with `fetch`. Every handler returns a DTO/`ResponseEntity` or an
explicit empty `204`; none returns a view name. There is no template engine, no
`templates/` directory, no template view resolver, no server-side `Model`, and
no redirect-based Post/Redirect/Get. The browser owns rendering; Spring owns
data, validation, and HTTP semantics.

`pom.xml` pulls `spring-boot-starter-webmvc` (Spring Boot 4.2.0, Java 25) and
the Thymeleaf starter is absent.

## One backend, one front door

| Layer | Code | Output |
| --- | --- | --- |
| Browser SPA | `static/index.html`, `static/js/app.js` | DOM built from JSON |
| Security filter chain | `SecurityConfig` | HTTP Basic, stateless |
| Controllers | `controller/*.java` | DTO records serialized by Jackson |
| Services | `service/*.java` | Entities inside transactions |
| Repositories | `repository/*.java` | Rows from MySQL |

Every controller injects a service interface through its constructor. A
controller never touches a repository and never returns an entity.

## Route map

| Method | Path | Controller method | Success |
| --- | --- | --- | --- |
| GET | `/api/posts` | `listPosts` | `200` + array |
| GET | `/api/posts/{id}` | `getPost` | `200` + object |
| POST | `/api/posts` | `createPost` | `201` + `Location` |
| PUT | `/api/posts/{id}` | `replacePost` | `200` + object |
| DELETE | `/api/posts/{id}` | `deletePost` | `204`, no body |
| POST | `/api/posts/{postId}/comments` | `addComment` | `201` + `Location` |
| DELETE | `/api/posts/{postId}/comments/{commentId}` | `deleteComment` | `204`, no body |
| POST | `/api/auth/register` | `register` | `201` + user |
| GET | `/api/auth/me` | `me` | `200` + user |
| GET | `/api/profile` | `getProfile` | `200` + user |
| PUT | `/api/profile` | `update` | `200` + user |

Class-level prefixes keep the paths out of every method:

| Class | Class-level `@RequestMapping` |
| --- | --- |
| `PostController` | `/api/posts` |
| `CommentController` | `/api/posts/{postId}/comments` |
| `AuthController` | `/api/auth` |
| `ProfileController` | `/api/profile` |

Route rules the project follows:

- The HTTP method carries the verb; paths stay noun-based (`/api/posts`, not
  `/api/getPosts`).
- Comments are nested under their post, so ownership is visible in the URL.
- Resource creation returns `201`; post and comment creation also add a
  `Location` header. Registration returns `201` with the user body.
- `DELETE` returns `204` with no body.
- `PUT` replaces the editable fields (`title`, `content`, `tags`), not a partial
  patch.
- Reads are protected too. Only `/`, static assets, `/error`, and
  `POST /api/auth/register` are public.

[Open `PostController.java:41`](../../src/main/java/com/example/demo/controller/PostController.java) ·
[Open `CommentController.java:29`](../../src/main/java/com/example/demo/controller/CommentController.java) ·
[Open `SecurityConfig.java:56`](../../src/main/java/com/example/demo/config/SecurityConfig.java)

## `@Controller` vs `@RestController`

| Type | Return value means | Resolution |
| --- | --- | --- |
| `@Controller` | A view name (`String`) or `ModelAndView` | `ViewResolver` renders a template |
| `@RestController` | The response body | `HttpMessageConverter` writes it |

`@RestController` is `@Controller` plus `@ResponseBody` on every method. The
return value goes through Jackson instead of a `ViewResolver`. The project no
longer uses `@Controller` because there is nothing to resolve: the HTML file is
served as a static resource and all dynamic data is JSON.

A practical consequence: with `@Controller`, a `String` is a view name and a DTO
has no matching return-value handler. With `@RestController`, the DTO is the
body, and a `String` would be written as a plain-text body.

## Mapping and parameter annotations

| Annotation | Binds / does | Project example |
| --- | --- | --- |
| `@RequestMapping` | Class-level path prefix | `PostController.java:41` |
| `@GetMapping` | GET route | `PostController.java:61` |
| `@PostMapping` | POST route | `PostController.java:95` |
| `@PutMapping` | PUT route | `PostController.java:116` |
| `@DeleteMapping` | DELETE route | `PostController.java:131` |
| `@PathVariable` | One path segment | `PostController.java:81` |
| `@RequestParam` | Query parameter | `PostController.java:62` |
| `@RequestBody` | Deserialize the JSON body | `PostController.java:96` |
| `@Valid` | Run Bean Validation before the method | `PostController.java:96` |
| `@ResponseStatus` | Declare a default status | `PostController.java:132` |
| `Authentication` | Current principal, injected without an annotation | `PostController.java:97` |

`@RequestParam` and `@PathVariable` values arrive as strings and are converted
to the declared type. `Long id` conversion failure produces `400`. A missing
optional query parameter becomes `null`; a missing required one is `400`.

There is no controller parameter for `Model`, `ModelAndView`, `BindingResult`,
`RedirectAttributes`, or `@ModelAttribute` in the current code. All of those
belong to the server-rendered architecture. (`ApiExceptionHandler` still reads
`MethodArgumentNotValidException.getBindingResult()`, but nothing binds errors
into a controller argument.)

## Two representative handlers

```java
@GetMapping
public List<PostSummaryResponse> listPosts(@RequestParam(name = "tag", required = false) String tag) {
    String filter = tag == null ? "" : tag.trim();
    List<Post> posts = filter.isEmpty()
            ? postService.findAll()
            : postService.findByTag(filter);

    return posts.stream()
            .map(PostController::toSummary)
            .toList();
}
```

[Open `PostController.java:61`](../../src/main/java/com/example/demo/controller/PostController.java)

```java
@PostMapping
public ResponseEntity<PostResponse> createPost(@Valid @RequestBody PostRequest request,
                                               Authentication authentication) {
    Post post = postService.create(request, authentication.getName());
    PostResponse detail = toDetail(post);

    return ResponseEntity
            .created(URI.create("/api/posts/" + post.getId()))
            .body(detail);
}
```

[Open `PostController.java:95`](../../src/main/java/com/example/demo/controller/PostController.java)

`ResponseEntity` is used only where the status or headers are non-default.
Ordinary reads and updates just return the DTO and let `200` stand.

## DTOs: the controller's contract

| DTO | Kind | Direction | Fields |
| --- | --- | --- | --- |
| `PostSummaryResponse` | record | out | `id`, `title`, `author`, `createdAt`, `tags` |
| `PostResponse` | record | out | summary fields + `content`, `comments` |
| `CommentResponse` | record | out | `id`, `content`, `author`, `createdAt` |
| `UserResponse` | record | out | `id`, `username`, `email`, `fullName`, `bio` |
| `PostRequest` | class | in | `title`, `content`, `tags` |
| `CommentRequest` | class | in | `content` |
| `RegisterRequest` | class | in | `username`, `email`, `fullName`, `password` |
| `ProfileRequest` | class | in | `fullName`, `bio` |

Response DTOs are records: immutable, no getters to write, and Jackson
serializes their accessor methods. Request DTOs are mutable classes with a
no-arg constructor and setters, which is the traditional Jackson binding shape.
Records also work for request bodies, but the project keeps one style for input.

Bean Validation lives on the request DTO:

| Constraint | Where | Message becomes |
| --- | --- | --- |
| `@NotBlank` | Title, content, comment, username, email, full name, password | `"Title is required."` |
| `@Size` | Length bounds on every text field | `"Title must be at most 150 characters."` |
| `@Email` | `RegisterRequest.email` | `"Enter a valid email address."` |
| `@Pattern` | Username characters | `"Username can contain letters, numbers, and underscores only."` |

[Open `PostRequest.java:11`](../../src/main/java/com/example/demo/dto/PostRequest.java) ·
[Open `RegisterRequest.java:13`](../../src/main/java/com/example/demo/dto/RegisterRequest.java)

Jackson behavior worth remembering:

- Record component names become JSON keys; `createdAt` is an ISO-8601 string
  because it is a `LocalDateTime`; `tags` and `comments` are arrays.
- `LocalDateTime` has no offset, so browsers parse it as local time. Use
  `Instant` or `OffsetDateTime` if clients span time zones.
- Spring Boot's defaults ignore unknown JSON properties, so a client may send
  extra keys without a `400`.
- No `@JsonProperty` or `@JsonIgnore` is needed because the DTOs are already
  shaped for the client.

A detail response looks like this (values illustrative):

```json
{
  "id": 1,
  "title": "Getting started with Spring Boot",
  "content": "This demo shows a REST API...",
  "author": "demo",
  "createdAt": "2026-12-08T10:15:30",
  "tags": ["boot", "java", "spring"],
  "comments": [
    { "id": 1, "content": "Welcome!", "author": "demo", "createdAt": "2026-12-08T10:20:00" }
  ]
}
```

### Why entities never leave the controller

Returning `Post` or `User` directly would:

1. Walk lazy associations after the transaction has closed, causing
   `LazyInitializationException`.
2. Serialize `User.password`.
3. Hit bidirectional cycles (`Post` → `Comment` → `Post`, `User` → `Post` →
   `User`).
4. Turn the persistence model into the public API contract.

Mapping is explicit and local:

| Mapper | Location | Produces |
| --- | --- | --- |
| `toSummary` | `PostController.java:143` | Feed card data |
| `toDetail` | `PostController.java:158` | Post + nested comments |
| `toComment` | `PostController.java:182` | Nested comment |
| `CommentResponse.from` | `CommentResponse.java:23` | Create-comment response |
| `UserResponse.from` | `UserResponse.java:23` | User/account/profile |

`tagNames` sorts tags alphabetically so the UI does not flicker between
insertion orders.

## Request lifecycle: `GET /api/posts`

```text
Basic filter -> DispatcherServlet -> HandlerMapping -> argument resolvers
             -> PostController -> PostService (@Transactional)
             -> PostRepository (@EntityGraph) -> DTO mapper -> Jackson -> 200
```

1. `BasicAuthenticationFilter` decodes the `Authorization` header and delegates
   to `CustomUserDetailsService`, which loads the user and lets BCrypt compare
   the password. Missing or bad credentials stop here with `401`; the controller
   is never called.
2. `DispatcherServlet` asks `RequestMappingHandlerMapping` for a handler. The
   class prefix `/api/posts` plus `@GetMapping` matches the request.
3. Argument resolvers read `?tag=` into the `String tag` parameter and inject
   the authenticated `Authentication` principal.
4. The controller trims the tag. `null` or blank calls `postService.findAll()`;
   a non-blank value calls `findByTag(filter)`.
5. `PostServiceImpl.findAll` is `@Transactional(readOnly = true)` and calls
   `postRepository.findAllWithAuthorAndTags()`.
6. The repository's `@EntityGraph(attributePaths = {"author", "tags"})` loads
   both associations in the same query, so the service can return detached
   entities whose fields are already initialized.
7. The controller streams the list through `toSummary`: `id`, `title`,
   `author.getUsername()`, inherited `createdAt`, and sorted tag names.
8. The returned `List<PostSummaryResponse>` is written by Jackson as
   `200 application/json`.

An unknown tag is not an error: the query returns an empty list and the client
renders its empty state. A non-numeric id on `/api/posts/{id}` is a `400`;
an id that does not exist is a `404`.

## Request lifecycle: `POST /api/posts`

1. Security authenticates the request exactly as above.
2. `@PostMapping` matches. `@RequestBody` selects a JSON message converter, so
   the request must send `Content-Type: application/json`; otherwise the
   result is `415`.
3. Jackson instantiates `PostRequest` and binds `title`, `content`, and `tags`.
4. `@Valid` runs the constraints. A failure raises
   `MethodArgumentNotValidException`; `ApiExceptionHandler` converts it to
   `400` with a `{field: message}` body, and the controller method never runs.
5. `Authentication` is resolved from the security context. `getName()` is the
   username, not the display name or email.
6. `postService.create` runs in a transaction:
   - `userRepository.findByUsername` loads the author.
   - A new `Post` is created; title and content are trimmed.
   - `author.addPost(post)` sets both sides of the relationship.
   - `addTags` splits on commas, trims, de-duplicates through a
     `LinkedHashSet`, rejects names over 50 characters with
     `InvalidTagException`, then reuses or creates each `Tag`.
   - `postRepository.save(post)` inserts the row.
7. `@PrePersist` in `BaseEntity` sets `createdAt`; the identity insert provides
   the id.
8. `toDetail(post)` maps the entity to `PostResponse`.
9. `ResponseEntity.created(...)` returns `201`, `Location: /api/posts/{id}`,
   and the JSON body.

`InvalidTagException` is mapped by the advice to `400 {"tags": "..."}`. Without
that handler it would surface as a `500`.

[Open `PostServiceImpl.java:77`](../../src/main/java/com/example/demo/service/PostServiceImpl.java) ·
[Open `BaseEntity.java:36`](../../src/main/java/com/example/demo/entity/BaseEntity.java)

## Status codes and error bodies

| Situation | Status | Body | Source |
| --- | --- | --- | --- |
| Missing or bad Basic credentials | `401` | Empty / framework error | Security entry point |
| Authenticated but not the author | `403` | Framework error | `@ResponseStatus` on `ForbiddenPostOperationException` / `ForbiddenCommentOperationException` |
| Post or comment does not exist | `404` | Framework error | `@ResponseStatus` on `*NotFoundException` |
| Invalid request body | `400` | `{field: message}` | `ApiExceptionHandler.java:28` |
| Tag longer than 50 characters | `400` | `{"tags": "..."}` | `ApiExceptionHandler.java:44` |
| Duplicate username or email | `409` | `{field: message}` | `ApiExceptionHandler.java:56` |
| Unique-constraint race | `409` | `{"error": "..."}` | `ApiExceptionHandler.java:67` |
| Non-numeric path id | `400` | Framework error | Type conversion |
| Wrong or missing `Content-Type` | `415` | Framework error | Message converter |
| Post/comment create | `201` | DTO + `Location` | `ResponseEntity` |
| Registration | `201` | `UserResponse` | `@ResponseStatus(CREATED)` |
| Successful delete | `204` | None | `@ResponseStatus(NO_CONTENT)` |

`ApiExceptionHandler` is a `@RestControllerAdvice`, so it applies to every
controller and writes JSON rather than a view. It keeps the first message per
field in a `LinkedHashMap`, preserving a stable order for the client.

Framework error bodies may contain infrastructure keys such as `timestamp`,
`status`, `error`, `path`, and `trace`. The SPA deliberately ignores those keys
and falls back to a message based on the status code.

## The static SPA

`index.html` is a single document with two top-level states: signed out and
signed in. `app.js` is loaded with `defer` and wires every control by id.
`style.css` supplies the design tokens, layout, cards, and form styles; `/css/**`
and `/js/**` are public so the signed-out screen is styled before login.

| Region | Element id | Purpose |
| --- | --- | --- |
| Auth panel | `#auth-panel` | Sign-in and registration forms, toggled by buttons |
| App shell | `#app-panel` | Hidden until `/api/auth/me` succeeds |
| Feed | `#feed-section`, `#post-list` | Tag filter, post cards, empty state |
| Detail | `#detail-panel` | Post body, edit form, comments |
| Compose | `#create-post-section` | Sidebar create-post form |
| Profile | `#profile-card` | Username/email facts plus editable full name and bio |

[Open `index.html:36`](../../src/main/resources/static/index.html) ·
[Open `index.html:117`](../../src/main/resources/static/index.html) ·
[Open `index.html:151`](../../src/main/resources/static/index.html)

`app.js` is organized by responsibility:

| Area | Examples |
| --- | --- |
| State | One `state` object: token, current user, posts, selected post, filter |
| DOM helpers | `byId`, `setText`, `setAlert`, `setStatus`, `setBusy` |
| API | `apiFetch`, `makeBasicToken`, `storeToken`, `clearToken` |
| Views | `showAuthPanel`, `enterApp`, `resetAppState` |
| Auth | `handleLogin`, `handleRegister`, `restoreSession` |
| Feed | `loadFeed`, `renderFeed`, `createPostCard` |
| Detail | `loadPost`, `renderDetail`, `startEditing`, `handleDeletePost` |
| Comments | `renderComments`, `handleCommentSubmit`, `deleteComment` |
| Profile | `loadProfile`, `handleProfileSubmit` |

### `apiFetch`: one exit point for every request

```js
const headers = new Headers(extraHeaders || {});
headers.set("Accept", "application/json");

if (fetchOptions.body !== undefined && !headers.has("Content-Type")) {
    headers.set("Content-Type", "application/json");
}

if (token) {
    headers.set("Authorization", `Basic ${token}`);
}
```

[Open `app.js:199`](../../src/main/resources/static/js/app.js)

The helper also:

- Returns `null` without parsing when the status is `204`.
- Reads `response.text()` and then `JSON.parse` inside `try/catch`, so an HTML
  framework error page does not throw a parse error.
- Wraps a network failure in a friendly "Could not reach the server" message.
- On `!response.ok`, builds an `Error` with `status` and `data`, and calls
  `handleSessionExpired()` for `401` unless the caller passed
  `skipAuthReset: true`.

### Credentials in `sessionStorage` (demo caveat)

Login Base64-encodes `username:password` and stores it under `authToken`.
`makeBasicToken` encodes the string as UTF-8 bytes before `btoa`, so non-Latin-1
passwords do not throw.

This is a demo trade-off, not a production pattern:

- Base64 is reversible; it is not encryption.
- `sessionStorage` is readable by any script on the origin, so one XSS bug
  exposes the password.
- The value survives reloads in the same tab and disappears when the tab closes.
- A real application should use HTTPS plus a short-lived token or a secure,
  `HttpOnly`, `SameSite` cookie.

Because authentication is a header on every request and the server creates no
session, there is no cookie for CSRF to abuse. That is why `csrf` is disabled at
`SecurityConfig.java:70`. The trade-off is that the client must attach
`Authorization` itself; nothing is stored in a cookie.

[Open `app.js:163`](../../src/main/resources/static/js/app.js) ·
[Open `app.js:178`](../../src/main/resources/static/js/app.js)

### Authentication flows

| Action | Request | Result |
| --- | --- | --- |
| Sign in | `GET /api/auth/me` with the candidate token | Store token, `enterApp(user)` |
| Register | `POST /api/auth/register` with no token | `201`, then `GET /me` with the new credentials |
| Restore tab | `GET /api/auth/me` with the stored token | `enterApp(user)` or the auth panel |
| Sign out | No request | Clear token and reset the DOM |

There is no `POST /login`. Basic authentication is validated by any protected
endpoint, and `/api/auth/me` is the cheapest call that also returns the user the
UI needs. Login passes `skipAuthReset: true`, so a wrong password shows "Invalid
username or password" without destroying a still-valid stored session.

Registration is public only for `POST`; the returned `UserResponse` does not
sign the user in, so the client verifies the same credentials with `/me` and
then stores the token.

### Feed, detail, and write flows

| Action | Request | UI update |
| --- | --- | --- |
| Load feed | `GET /api/posts` | Render summaries or empty state |
| Filter | `GET /api/posts?tag=<encoded>` | Change heading and clear-filter button |
| Open post | `GET /api/posts/{id}` | Render content, tags, comments |
| Create post | `POST /api/posts` | Reset form, reload feed, open new post |
| Edit post | `PUT /api/posts/{id}` | Replace selected post, reload feed |
| Delete post | `DELETE /api/posts/{id}` | Close detail, reload feed |
| Add comment | `POST /api/posts/{id}/comments` | Reload the detail |
| Delete comment | `DELETE /api/posts/{id}/comments/{commentId}` | Reload the detail |
| Load profile | `GET /api/profile` | Fill full name and bio |
| Save profile | `PUT /api/profile` | Update local user, show "Profile updated." |

The tag is encoded with `encodeURIComponent` before it becomes a query string.
The edit and delete buttons are shown only when
`post.author === currentUser.username`, but that is cosmetic: the server checks
the author again and returns `403` if the client lies.

### `401` handling

`apiFetch` is the only place that reacts to an expired or rejected token:

1. `handleSessionExpired()` clears the token.
2. `resetAppState()` clears the feed, detail, comments, forms, and profile.
3. The auth panel is shown with "Your session has expired" only if a token
   existed.

The read loaders (`loadFeed`, `loadPost`, `loadProfile`) check
`error.status === 401` and return early so they do not overwrite that message.
Login and registration are the exception: they opt out with `skipAuthReset`
because a `401` there means bad credentials, not an expired session.

### Error-message mapping

The API returns `{field: message}` for validation failures. `errorMessageFrom`
turns that into one sentence:

- `{"title": "Title is required."}` becomes `Title: Title is required.`
- camelCase field names are spaced and capitalized by `labelForField`
  (`fullName` → `Full Name`).
- `message` is used as-is; `error`, `status`, `path`, `timestamp`, and `trace`
  are ignored.
- With no usable field message, it falls back by status:

| Status | Fallback |
| --- | --- |
| `400` | "Please check the form and try again." |
| `401` | "Invalid username or password." |
| `403` | "You are not allowed to do that." |
| `404` | "That item could not be found." |
| `409` | "That username or email is already registered." |
| `500` | "The server encountered an error. Please try again." |

The `DataIntegrityViolationException` race body has only an `error` key, which
the mapper ignores, so the `409` fallback is what the user sees.

[Open `app.js:121`](../../src/main/resources/static/js/app.js)

### XSS safety without a template engine

Thymeleaf escaped `${...}` automatically with `th:text`. In the SPA that
responsibility moved to JavaScript, and the rule is simple: create nodes and set
`textContent`; never build markup from data.

| Safe pattern | Where |
| --- | --- |
| `element.textContent = value` | Titles, authors, comments, tags, profile fields |
| `container.replaceChildren()` | Clearing the feed, comments, and tag lists |
| `document.createElement(...)` + `append(...)` | Cards, comment rows, tag pills |
| `input.value = ...` | Edit and profile forms |

Titles, content, comments, tags, usernames, and bios are all user-controlled.
Assigning any of them to `innerHTML` would let a post title such as
`<img src=x onerror=alert(1)>` execute. The static assets contain no
`innerHTML`, `insertAdjacentHTML`, or `outerHTML` usage; the only occurrence is
a comment explaining the rule.

Interactive elements are `<button>` elements with `addEventListener`, not
`<a href>` values built from data, so there is also no `javascript:` URL path.
`document.title` and textarea `.value` are text assignments, not HTML parsing.

## `open-in-view: false`

```yaml
spring:
  jpa:
    open-in-view: false
```

[Open `application.yaml:17`](../../src/main/resources/application.yaml)

Spring Boot defaults Open Session in View to `true`. That keeps the
`EntityManager` open for the whole web request, so a template or serializer can
trigger lazy loads while rendering. This project disables it, which scopes the
persistence context to the service transaction.

The consequence is deliberate: when `PostServiceImpl` returns, the transaction
has ended, and the controller maps a detached entity. Every association touched
by the mapper must already be initialized. That is why the repositories fetch
the exact graphs the responses need, inside the transaction:

| Repository method | Entity graph | Used by |
| --- | --- | --- |
| `findAllWithAuthorAndTags` | `author`, `tags` | Feed |
| `findAllByTagName` | `author`, `tags` | Tag filter |
| `findDetailedById` | `author`, `author.profile`, `tags`, `comments`, `comments.author` | Detail, update |
| `findByUsername` | `profile` | Account endpoints and author lookups |

[Open `PostRepository.java:37`](../../src/main/java/com/example/demo/repository/PostRepository.java) ·
[Open `UserRepository.java:25`](../../src/main/java/com/example/demo/repository/UserRepository.java)

If you add a field to a response DTO, you must also add its association to the
entity graph. Otherwise the first access outside the transaction throws
`LazyInitializationException` and the endpoint becomes a `500`.

Two graph details matter in `toDetail`:

- The graph joins two collections (`tags` and `comments`), so the SQL result is
  a cartesian product. `select distinct` de-duplicates posts, but the `comments`
  list can repeat a comment once per tag. `toDetail` calls `.distinct()` on the
  stream to keep the list stable.
- `Post.comments` is annotated `@OrderBy("createdAt ASC")`, so the order is
  defined by JPA rather than by the response mapper.

`UserResponse.from` reads `user.getProfile()`, a lazy one-to-one. For existing
users this works only because `findByUsername` declares
`@EntityGraph(attributePaths = "profile")`; the registration path sets the
profile in memory. Re-enabling OSIV would hide these mistakes rather than fix
the queries.

## What changed from the Thymeleaf version

| Thymeleaf version | Current version |
| --- | --- |
| `@Controller` returning view names | `@RestController` returning DTOs |
| `templates/**/*.html` + fragments | `static/index.html` + `app.js` DOM |
| `Model.addAttribute(...)` | JSON body serialized by Jackson |
| `@ModelAttribute` + `BindingResult` | `@RequestBody` + `@Valid` + `ApiExceptionHandler` |
| `th:field`, `th:errors`, `th:each` | Form inputs and `textContent` rendering |
| `redirect:/posts/{id}` (Post/Redirect/Get) | `201` + `Location`; SPA updates state |
| Form login, session, CSRF token | HTTP Basic, `STATELESS`, CSRF disabled |
| Separate HTML and API filter chains | One security chain |
| `GlobalControllerAdvice` adds `currentUsername` | `GET /api/auth/me` returns the user |
| `th:text` escaping | `textContent` + `replaceChildren` |

## Common traps

- A `String` returned from a `@Controller` method is a view name, and a DTO has
  no matching return-value handler. Use `@RestController` for body responses.
- `@Valid` only does something on a bound argument. Dropping it skips
  validation and pushes bad input into the service.
- `@Valid` cascades validation into a bean; it does not declare constraints.
  Constraints on `@PathVariable` / `@RequestParam` are a separate
  method-validation concern.
- A `POST` without `Content-Type: application/json` is `415`, not a validation
  error.
- Returning an entity invites lazy-loading failures, password leakage, and
  cycles.
- With `open-in-view: false`, an association missing from the entity graph fails
  during mapping, after the transaction.
- `401` is produced by the security filter, before MVC. A controller slice test
  will not reproduce it without security configured.
- A `204` has no body; do not call `response.json()` unconditionally.
- The `?tag=` value must be encoded; otherwise spaces and `&` break the query.
- An unknown tag is `200 []`, not `404`.
- The comment `Location` header points at
  `/api/posts/{postId}/comments/{commentId}`, but no GET route serves a single
  comment. The header is still the correct resource identifier.
- Hiding edit/delete buttons in the SPA is not authorization; the server still
  enforces authorship with `403`.
- Base64 credentials in `sessionStorage` are readable by XSS. Treat them as a
  demo shortcut.
- One `innerHTML` assignment undoes the XSS safety of the whole file.

## 60-second self-check

1. What does `@RestController` add to `@Controller`, and what happens if a
   `@Controller` method returns a DTO?
2. Which annotation reads a path segment, which reads a query parameter, and
   which reads the JSON body?
3. Where does `MethodArgumentNotValidException` come from, and which class turns
   it into a `400` field map?
4. Why can the controller call `post.getComments()` after the service returns
   when `open-in-view` is `false`?
5. Trace `GET /api/posts` from the Basic filter to the JSON array.
6. Trace `POST /api/posts`, including validation, tag handling, `201`, and
   `Location`.
7. Why does login call `GET /api/auth/me` instead of `POST /login`?
8. What does `apiFetch` do on `401`, and why do the read loaders also check the
   status?
9. Why is `innerHTML` banned in `app.js`, and what replaces it?
10. Why is there no CSRF token in this application?

## File map

- [PostController.java](../../src/main/java/com/example/demo/controller/PostController.java)
- [CommentController.java](../../src/main/java/com/example/demo/controller/CommentController.java)
- [AuthController.java](../../src/main/java/com/example/demo/controller/AuthController.java)
- [ProfileController.java](../../src/main/java/com/example/demo/controller/ProfileController.java)
- [ApiExceptionHandler.java](../../src/main/java/com/example/demo/controller/api/ApiExceptionHandler.java)
- [SecurityConfig.java](../../src/main/java/com/example/demo/config/SecurityConfig.java)
- [dto/](../../src/main/java/com/example/demo/dto)
- [PostRepository.java](../../src/main/java/com/example/demo/repository/PostRepository.java)
- [application.yaml](../../src/main/resources/application.yaml)
- [index.html](../../src/main/resources/static/index.html)
- [app.js](../../src/main/resources/static/js/app.js)
- [style.css](../../src/main/resources/static/css/style.css)
