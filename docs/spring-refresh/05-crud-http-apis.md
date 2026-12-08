---
title: "CRUD and HTTP APIs"
subtitle: "Short-term refresh · 5 of 7 · Project-based notes"
---

This project is a REST-only Spring Boot backend. Every controller is a
`@RestController` under `/api/**`, every request and response is JSON, and there
is no server-rendered view, form post, or redirect anywhere in the application.
CRUD is expressed with the four HTTP methods the protocol already defines:
GET to read, POST to create, PUT to replace, DELETE to remove.

## Why CRUD maps to these four verbs

| Method | Safe? | Idempotent? | Use in this project |
| --- | --- | --- | --- |
| GET | Yes | Yes | List posts, read one post, read the current user or profile |
| POST | No | No | Create a post, create a comment, register a user |
| PUT | No | Yes | Replace a post, replace the profile |
| DELETE | No | Yes | Delete a post, delete a comment |

**Safe** means the method must not change state. **Idempotent** means repeating
the identical request leaves the server in the same final state as sending it
once. POST is neither: two identical `POST /api/posts` calls create two rows.

PUT is a **full replacement** here, not a partial update:

- `PostRequest` carries every client-editable field: `title`, `content`, `tags`.
  There is no separate patch DTO and no "field absent means keep the old value"
  logic.
- `PostServiceImpl.update` assigns `title` and `content`, then calls
  `post.getTags().clear()` and re-resolves the submitted tag string. Sending
  `"tags": ""` removes all tags; sending only a new tag replaces the old set.
- Omitting `title` or `content` does **not** leave the old value in place.
  `@NotBlank` rejects the body with 400, so the client cannot accidentally turn
  a replace into a partial update.
- Fields the client does not own (`id`, `author`, `createdAt`, `comments`) are
  never read from the body. Only the editable representation is replaced.

The same reasoning applies to `PUT /api/profile`, which replaces `fullName` and
`bio`; a missing `bio` is normalized to `""`, not preserved.

[Open `PostServiceImpl.java:96`](../../src/main/java/com/example/demo/service/PostServiceImpl.java) ·
[Open `PostServiceImpl.java:103`](../../src/main/java/com/example/demo/service/PostServiceImpl.java) ·
[Open `PostRequest.java:11`](../../src/main/java/com/example/demo/dto/PostRequest.java)

## Complete endpoint table

All paths below are relative to `http://localhost:8080`. Every endpoint except
`POST /api/auth/register` requires HTTP Basic credentials.

| # | Method and path | Operation | Success | Backing service method | Controller (line) |
| --- | --- | --- | --- | --- | --- |
| 1 | `GET /api/posts?tag=` | List the feed; optional case-insensitive tag filter | `200` JSON array | `PostServiceImpl.findAll` / `findByTag` | `listPosts` at `PostController.java:62` |
| 2 | `GET /api/posts/{id}` | Read one post with content and comments | `200` JSON object | `PostServiceImpl.findDetailedById` | `getPost` at `PostController.java:81` |
| 3 | `POST /api/posts` | Create a post for the current user | `201` + `Location` + body | `PostServiceImpl.create` | `createPost` at `PostController.java:96` |
| 4 | `PUT /api/posts/{id}` | Replace title, content, and tags; author only | `200` + body | `PostServiceImpl.update` | `replacePost` at `PostController.java:117` |
| 5 | `DELETE /api/posts/{id}` | Delete a post and its comments; author only | `204` empty body | `PostServiceImpl.delete` | `deletePost` at `PostController.java:133` |
| 6 | `POST /api/posts/{postId}/comments` | Add a comment to a post | `201` + `Location` + body | `CommentServiceImpl.addComment` | `addComment` at `CommentController.java:52` |
| 7 | `DELETE /api/posts/{postId}/comments/{commentId}` | Delete a comment; comment author only | `204` empty body | `CommentServiceImpl.deleteComment` | `deleteComment` at `CommentController.java:69` |
| 8 | `GET /api/auth/me` | Read the authenticated account | `200` + `UserResponse` | `UserServiceImpl.getByUsername` | `me` at `AuthController.java:58` |
| 9 | `POST /api/auth/register` | Register an account and profile (public) | `201` + `UserResponse` | `UserServiceImpl.register` | `register` at `AuthController.java:47` |
| 10 | `GET /api/profile` | Read the current user's profile | `200` + `UserResponse` | `UserServiceImpl.getByUsername` | `getProfile` at `ProfileController.java:43` |
| 11 | `PUT /api/profile` | Replace full name and bio | `200` + `UserResponse` | `UserServiceImpl.updateProfile` | `update` at `ProfileController.java:55` |

There is no comment read endpoint. Comments are embedded in the post detail at
`GET /api/posts/{id}`, ordered by creation time.

[Open `PostController.java:41`](../../src/main/java/com/example/demo/controller/PostController.java) ·
[Open `CommentController.java:29`](../../src/main/java/com/example/demo/controller/CommentController.java) ·
[Open `AuthController.java:24`](../../src/main/java/com/example/demo/controller/AuthController.java) ·
[Open `ProfileController.java:22`](../../src/main/java/com/example/demo/controller/ProfileController.java)

## Post operations in detail

GET and DELETE take no request body; the resource is identified by the path
(plus the optional `tag` query parameter for the feed). Only POST and PUT read
a JSON body.

### GET /api/posts?tag=

`tag` is optional (`required = false`). The controller trims it; a null or blank
value falls back to the full feed. A non-blank value goes to `findByTag`, whose
JPQL compares tag names case-insensitively. Both queries order by
`p.createdAt desc`, so the newest post is first.

```java
@GetMapping
public List<PostSummaryResponse> listPosts(@RequestParam(name = "tag", required = false) String tag) {
    String filter = tag == null ? "" : tag.trim();
    List<Post> posts = filter.isEmpty()
            ? postService.findAll()
            : postService.findByTag(filter);
    return posts.stream().map(PostController::toSummary).toList();
}
```

[Open `PostController.java:61`](../../src/main/java/com/example/demo/controller/PostController.java) ·
[Open `PostRepository.java:28`](../../src/main/java/com/example/demo/repository/PostRepository.java)

- Success: `200 OK`, array of `PostSummaryResponse`.
- Errors: `401` without credentials, `500` for an unexpected failure.
- An unknown tag is not an error; it returns `[]`.

### GET /api/posts/{id}

```java
@GetMapping("/{id}")
public PostResponse getPost(@PathVariable("id") Long id) {
    Post post = postService.findDetailedById(id)
            .orElseThrow(() -> new PostNotFoundException(id));
    return toDetail(post);
}
```

[Open `PostController.java:80`](../../src/main/java/com/example/demo/controller/PostController.java)

- Success: `200 OK`, one `PostResponse` including `content`, `tags`, and
  `comments`.
- Errors: `401`, `404` when `PostNotFoundException` is thrown, `400` when `{id}`
  is not numeric (type conversion failure), `500` otherwise.

### POST /api/posts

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

Request body (`application/json`):

```json
{"title":"Hello REST","content":"Body text","tags":"spring, api"}
```

`tags` is one comma-separated string, not a JSON array. The service trims the
title and content, splits the tag string, trims each part, drops blanks and
duplicates, and reuses existing tags case-insensitively.

- Success: `201 Created`, `Location: /api/posts/{id}`, body is the full
  `PostResponse` (including an empty `comments` array).
- Errors: `400` for bean-validation failures or an overlong tag, `401` without
  credentials, `500` if the authenticated principal is missing from the database.

### PUT /api/posts/{id}

```java
@PutMapping("/{id}")
public PostResponse replacePost(@PathVariable("id") Long id,
                                @Valid @RequestBody PostRequest request,
                                Authentication authentication) {
    return toDetail(postService.update(id, request, authentication.getName()));
}
```

[Open `PostController.java:116`](../../src/main/java/com/example/demo/controller/PostController.java)

Request body has exactly the same shape as create:

```json
{"title":"Updated title","content":"New body","tags":"spring"}
```

The service loads the post, rejects a non-author, overwrites title and content,
clears the tag associations, re-adds the submitted tags, and saves.

- Success: `200 OK` with the updated detail body (comments are preserved).
- Errors: `400` validation/tag failure, `401` unauthenticated, `403`
  authenticated non-author, `404` missing post, `500` unexpected failure.
- Idempotent: the same body sent twice leaves the same title, content, and tags.

### DELETE /api/posts/{id}

```java
@DeleteMapping("/{id}")
@ResponseStatus(HttpStatus.NO_CONTENT)
public void deletePost(@PathVariable("id") Long id, Authentication authentication) {
    postService.delete(id, authentication.getName());
}
```

[Open `PostController.java:131`](../../src/main/java/com/example/demo/controller/PostController.java)

- Success: `204 No Content`, empty body.
- Errors: `401` unauthenticated, `403` authenticated non-author, `404` missing
  post, `500` unexpected failure.
- Repeating a successful DELETE ends with the same state but the second call
  returns `404`, because the resource is gone.
- `Post.comments` uses `cascade = CascadeType.ALL` and `orphanRemoval = true`, so
  deleting a post also deletes its comments. `Post.tags` is many-to-many, so the
  join rows disappear while the shared tag rows remain.

[Open `PostServiceImpl.java:114`](../../src/main/java/com/example/demo/service/PostServiceImpl.java) ·
[Open `Post.java:39`](../../src/main/java/com/example/demo/entity/Post.java)

## Comment operations in detail

Comments are always addressed through their post:
`/api/posts/{postId}/comments`. The post id in the path is part of the
resource identity, not a hint.

### POST /api/posts/{postId}/comments

```java
@PostMapping
public ResponseEntity<CommentResponse> addComment(@PathVariable("postId") Long postId,
                                                  @Valid @RequestBody CommentRequest request,
                                                  Authentication authentication) {
    Comment comment = commentService.addComment(postId, request, authentication.getName());
    return ResponseEntity.created(URI.create("/api/posts/" + postId + "/comments/" + comment.getId()))
            .body(CommentResponse.from(comment));
}
```

[Open `CommentController.java:51`](../../src/main/java/com/example/demo/controller/CommentController.java)

Request body:

```json
{"content":"A REST comment"}
```

- Success: `201 Created`,
  `Location: /api/posts/{postId}/comments/{commentId}`, body is
  `CommentResponse`.
- Errors: `400` blank or over-1000-character content, `401` unauthenticated,
  `404` missing post, `500` if the principal is missing from the database.

The service resolves the post first (`PostNotFoundException` → 404), then the
author by username, then saves the comment with both associations set.

[Open `CommentServiceImpl.java:43`](../../src/main/java/com/example/demo/service/CommentServiceImpl.java)

### DELETE /api/posts/{postId}/comments/{commentId}

```java
@DeleteMapping("/{commentId}")
@ResponseStatus(HttpStatus.NO_CONTENT)
public void deleteComment(@PathVariable("postId") Long postId,
                          @PathVariable("commentId") Long commentId,
                          Authentication authentication) {
    commentService.deleteComment(postId, commentId, authentication.getName());
}
```

[Open `CommentController.java:67`](../../src/main/java/com/example/demo/controller/CommentController.java)

- Success: `204 No Content`, empty body; the row is removed through
  `post.removeComment(comment)` and orphan removal.
- Errors: `401` unauthenticated, `403` authenticated non-author, `404` when the
  comment does not exist **or belongs to a different post**, `500` otherwise.

The "wrong post" case deliberately returns `404` rather than `403`, so a caller
cannot probe whether a comment id exists on another post. The order of checks in
`deleteComment` is: load comment (404), verify post id (404), verify author
(403), then remove.

[Open `CommentServiceImpl.java:62`](../../src/main/java/com/example/demo/service/CommentServiceImpl.java) ·
[Open `CommentServiceImpl.java:65`](../../src/main/java/com/example/demo/service/CommentServiceImpl.java) ·
[Open `CommentServiceImpl.java:68`](../../src/main/java/com/example/demo/service/CommentServiceImpl.java)

## Auth and profile operations

| Endpoint | Request body | Success body | Notes |
| --- | --- | --- | --- |
| `POST /api/auth/register` | `username`, `email`, `fullName`, `password` | `UserResponse` | Public; `201` but no `Location` header |
| `GET /api/auth/me` | — | `UserResponse` | Identifies the user from Basic credentials |
| `GET /api/profile` | — | `UserResponse` | Same record shape as `/me` |
| `PUT /api/profile` | `fullName`, `bio` | `UserResponse` | Full replace; `null` bio becomes `""` |

Registration hides the password: `UserResponse` contains only `id`, `username`,
`email`, `fullName`, and `bio`. The raw password is hashed with BCrypt in
`UserServiceImpl.register` and never serialized.

[Open `AuthController.java:45`](../../src/main/java/com/example/demo/controller/AuthController.java) ·
[Open `UserServiceImpl.java:41`](../../src/main/java/com/example/demo/service/UserServiceImpl.java) ·
[Open `UserResponse.java:15`](../../src/main/java/com/example/demo/dto/UserResponse.java)

`GET /api/auth/me` and both profile endpoints use
`authentication.getName()`; a client cannot request another user's account.
An unauthenticated call never reaches the controller and returns `401`.

## Status codes

| Code | Meaning | Project example |
| --- | --- | --- |
| `200` | OK | `GET /api/posts`, `GET /api/posts/{id}`, `PUT /api/posts/{id}`, `GET /api/auth/me`, `GET`/`PUT /api/profile` |
| `201` | Created | `POST /api/posts`, `POST /api/posts/{postId}/comments`, `POST /api/auth/register` |
| `204` | No Content | `DELETE /api/posts/{id}`, `DELETE /api/posts/{postId}/comments/{commentId}` |
| `400` | Bad Request | Blank title/content/comment, oversized field, overlong tag, malformed JSON, non-numeric path id |
| `401` | Unauthorized | Any protected endpoint without valid Basic credentials |
| `403` | Forbidden | Authenticated user is not the post author or comment author |
| `404` | Not Found | Missing post, missing comment, or comment addressed through the wrong post |
| `409` | Conflict | Registration reuses a username or email, including a unique-constraint race |
| `500` | Internal Server Error | Unexpected failure, such as an authenticated principal absent from the database |

### Why there is no 302

`302 Found` is a *redirection* status: it exists so a server can tell a browser
to fetch another URL. This backend never does that.

- Every controller is `@RestController`, so a return value is written to the
  response body by Jackson; no method returns a view name that could be
  resolved to a redirect.
- A successful create answers `201 Created` with a `Location` header — the REST
  equivalent of pointing at the new resource. `ResponseEntity.created(...)`
  sets the status and header; it does not redirect.
- Security is stateless HTTP Basic. There is no interactive login flow to
  redirect to, so an unauthenticated request gets the `401` challenge directly.

[Open `SecurityConfig.java:68`](../../src/main/java/com/example/demo/config/SecurityConfig.java) ·
[Open `SecurityConfig.java:69`](../../src/main/java/com/example/demo/config/SecurityConfig.java)

## Validation and error mapping

### Bean Validation field map

`@Valid @RequestBody` runs Bean Validation before the controller body executes.
`MethodArgumentNotValidException` is caught by `ApiExceptionHandler` and
serialized as a flat `field → message` object.

| DTO | Field | Constraints | Message on failure |
| --- | --- | --- | --- |
| `PostRequest` | `title` | `@NotBlank`, `@Size(max=150)` | "Title is required." / "Title must be at most 150 characters." |
| `PostRequest` | `content` | `@NotBlank`, `@Size(max=10000)` | "Content is required." / "Content must be at most 10000 characters." |
| `PostRequest` | `tags` | `@Size(max=200)` | "Tags must be at most 200 characters." |
| `CommentRequest` | `content` | `@NotBlank`, `@Size(max=1000)` | "Comment is required." / "Comment must be at most 1000 characters." |
| `RegisterRequest` | `username` | `@NotBlank`, `@Size(min=3,max=50)`, `@Pattern("^[a-zA-Z0-9_]+$")` | required / length / allowed-characters messages |
| `RegisterRequest` | `email` | `@NotBlank`, `@Email`, `@Size(max=120)` | required / valid-email / length messages |
| `RegisterRequest` | `fullName` | `@NotBlank`, `@Size(max=100)` | required / length messages |
| `RegisterRequest` | `password` | `@NotBlank`, `@Size(min=8,max=72)` | required / length messages |
| `ProfileRequest` | `fullName` | `@NotBlank`, `@Size(max=100)` | required / length messages |
| `ProfileRequest` | `bio` | `@Size(max=500)` | "Bio must be at most 500 characters." |

[Open `ApiExceptionHandler.java:28`](../../src/main/java/com/example/demo/controller/api/ApiExceptionHandler.java) ·
[Open `PostRequest.java:11`](../../src/main/java/com/example/demo/dto/PostRequest.java) ·
[Open `CommentRequest.java:11`](../../src/main/java/com/example/demo/dto/CommentRequest.java) ·
[Open `RegisterRequest.java:13`](../../src/main/java/com/example/demo/dto/RegisterRequest.java) ·
[Open `ProfileRequest.java:11`](../../src/main/java/com/example/demo/dto/ProfileRequest.java)

Validation error body example:

```json
{"title":"Title is required.","content":"Content is required."}
```

`LinkedHashMap` plus `putIfAbsent` keeps the field order stable and reports one
message per field.

### Overlong tag: two layers

1. The whole `tags` string is capped at 200 characters by `@Size`, so one huge
   input never reaches the service.
2. A single tag longer than 50 characters fits inside a 200-character string, so
   `PostServiceImpl.addTags` checks each trimmed name against
   `Tag.MAX_NAME_LENGTH` and throws `InvalidTagException`.
   `ApiExceptionHandler` maps that to `400` with `{"tags":"Each tag must be at most 50 characters."}`.

[Open `PostServiceImpl.java:155`](../../src/main/java/com/example/demo/service/PostServiceImpl.java) ·
[Open `Tag.java:25`](../../src/main/java/com/example/demo/entity/Tag.java) ·
[Open `ApiExceptionHandler.java:44`](../../src/main/java/com/example/demo/controller/api/ApiExceptionHandler.java)

This second check matters because the database column is `length = 50`; without
it, the oversized name would fail at flush as a generic data-integrity error
instead of a correctable `400`.

### Missing post or comment

`PostNotFoundException` and `CommentNotFoundException` are annotated
`@ResponseStatus(HttpStatus.NOT_FOUND)`, so Spring's
`ResponseStatusExceptionResolver` produces `404` without a custom handler. That
covers `GET`/`PUT`/`DELETE` on a missing post and `POST` comments on a missing
post, plus a missing or mismatched comment on delete.

[Open `PostNotFoundException.java:9`](../../src/main/java/com/example/demo/service/PostNotFoundException.java) ·
[Open `CommentNotFoundException.java:10`](../../src/main/java/com/example/demo/service/CommentNotFoundException.java)

### Duplicate registration

`UserServiceImpl.register` checks `existsByUsername` and `existsByEmail` before
inserting and throws `DuplicateUserException(field, message)`. The handler
returns `409` with the offending field as the key:

```json
{"username":"Username is already taken."}
```

A concurrent registration that slips past the pre-check hits the database unique
constraint; `DataIntegrityViolationException` is mapped to `409` with
`{"error":"Username or email is already taken."}`.

[Open `UserServiceImpl.java:45`](../../src/main/java/com/example/demo/service/UserServiceImpl.java) ·
[Open `ApiExceptionHandler.java:56`](../../src/main/java/com/example/demo/controller/api/ApiExceptionHandler.java) ·
[Open `ApiExceptionHandler.java:67`](../../src/main/java/com/example/demo/controller/api/ApiExceptionHandler.java)

### Non-author ownership

Ownership is a service rule, not a security-filter rule: any authenticated user
may reach the controller, and the service compares the stored author's username
with `authentication.getName()`.

- `PostServiceImpl.requireAuthor` throws `ForbiddenPostOperationException`,
  annotated `@ResponseStatus(HttpStatus.FORBIDDEN)` → `403`.
- `CommentServiceImpl.deleteComment` throws
  `ForbiddenCommentOperationException`, also `403`.

The distinction matters: `401` means "authenticate", `403` means "you are
authenticated but this resource is not yours". Note the deliberate exception:
a comment reached through the wrong post id is `404`, not `403`.

[Open `PostServiceImpl.java:129`](../../src/main/java/com/example/demo/service/PostServiceImpl.java) ·
[Open `ForbiddenPostOperationException.java:9`](../../src/main/java/com/example/demo/service/ForbiddenPostOperationException.java) ·
[Open `ForbiddenCommentOperationException.java:10`](../../src/main/java/com/example/demo/service/ForbiddenCommentOperationException.java)

## `@RestController` vs `@Controller`

| Annotation | What a return value means | Used here? |
| --- | --- | --- |
| `@Controller` | A view name resolved by a `ViewResolver` (for example, a template) | No |
| `@RestController` | The response body, serialized by `HttpMessageConverter`s (Jackson for JSON) | Yes, all four controllers |

`@RestController` is a meta-annotation that combines `@Controller` and
`@ResponseBody`. `@ResponseBody` tells Spring MVC to write the returned object
straight to the response instead of treating a `String` as a view name. That is
why `PostController.getPost` can return `PostResponse` and the client receives
JSON.

Every controller in this project uses it:

```java
@RestController
@RequestMapping("/api/posts")
public class PostController { ... }
```

```java
@RestController
@RequestMapping("/api/posts/{postId}/comments")
public class CommentController { ... }
```

```java
@RestController
@RequestMapping("/api/auth")
public class AuthController { ... }
```

```java
@RestController
@RequestMapping("/api/profile")
public class ProfileController { ... }
```

[Open `PostController.java:40`](../../src/main/java/com/example/demo/controller/PostController.java) ·
[Open `CommentController.java:28`](../../src/main/java/com/example/demo/controller/CommentController.java) ·
[Open `AuthController.java:23`](../../src/main/java/com/example/demo/controller/AuthController.java) ·
[Open `ProfileController.java:21`](../../src/main/java/com/example/demo/controller/ProfileController.java)

Consequences:

- No method returns a `String` view name; there are no templates.
- No handler returns `"redirect:..."`; success is expressed with status codes
  and, for creates, a `Location` header.
- Error responses come from `@RestControllerAdvice` (`ApiExceptionHandler`) or
  from `@ResponseStatus` on the exception, not from an error view.
- The controllers return DTO records rather than entities, so lazy associations
  (`Post.comments`, `Post.tags`, `Comment.author`) cannot leak into JSON.

`ApiExceptionHandler` is the REST error channel: it returns
`Map<String,String>` bodies that Jackson serializes.

[Open `ApiExceptionHandler.java:19`](../../src/main/java/com/example/demo/controller/api/ApiExceptionHandler.java) ·
[Open `PostController.java:158`](../../src/main/java/com/example/demo/controller/PostController.java)

## curl examples

The seeded account is `demo` / `password`. `-i` prints the status line and
headers, which is how the `201`/`Location` and `204` contracts are verified.

```bash
# List the feed
curl -i -u demo:password http://localhost:8080/api/posts

# Filter by tag
curl -i -u demo:password "http://localhost:8080/api/posts?tag=spring"

# Read one post
curl -i -u demo:password http://localhost:8080/api/posts/1

# Create a post: expect 201 Created and Location: /api/posts/{id}
curl -i -u demo:password -X POST http://localhost:8080/api/posts \
  -H "Content-Type: application/json" \
  -d '{"title":"Hello REST","content":"Created over HTTP","tags":"spring, api"}'

# Replace a post: expect 200 and the updated body
curl -i -u demo:password -X PUT http://localhost:8080/api/posts/1 \
  -H "Content-Type: application/json" \
  -d '{"title":"Updated title","content":"New body","tags":"spring"}'

# Delete a post: expect 204 with no body
curl -i -u demo:password -X DELETE http://localhost:8080/api/posts/1

# Add a comment: expect 201 and Location: /api/posts/1/comments/{id}
curl -i -u demo:password -X POST http://localhost:8080/api/posts/1/comments \
  -H "Content-Type: application/json" \
  -d '{"content":"A REST comment"}'

# Delete a comment: expect 204
curl -i -u demo:password -X DELETE http://localhost:8080/api/posts/1/comments/1
```

Failure checks:

```bash
# No credentials: 401
curl -i http://localhost:8080/api/posts

# Blank title: 400 with a field map
curl -i -u demo:password -X POST http://localhost:8080/api/posts \
  -H "Content-Type: application/json" \
  -d '{"title":"","content":"Body"}'
# {"title":"Title is required."}

# Missing post: 404
curl -i -u demo:password http://localhost:8080/api/posts/999999
```

`-u demo:password` sends `Authorization: Basic ...` on every request, which is
why no cookie jar is needed. Register is the only endpoint that works without
credentials:

```bash
curl -i -X POST http://localhost:8080/api/auth/register \
  -H "Content-Type: application/json" \
  -d '{"username":"newuser","email":"new@example.com","fullName":"New User","password":"secret123"}'
```

[Open `SecurityConfig.java:65`](../../src/main/java/com/example/demo/config/SecurityConfig.java)

## JSON response examples

### Post summary (one element of `GET /api/posts`)

```json
{
  "id": 1,
  "title": "Getting started with Spring Boot",
  "author": "demo",
  "createdAt": "2026-12-08T10:15:30",
  "tags": ["boot", "java", "spring"]
}
```

Summary fields come from `PostSummaryResponse`: no `content`, no `comments`, no
entity references. Tags are sorted alphabetically by `PostController.tagNames`.

### Post detail (`GET /api/posts/1`, `POST`, `PUT`)

```json
{
  "id": 1,
  "title": "Getting started with Spring Boot",
  "content": "This demo shows a REST API, JPA relationships, and MySQL persistence.",
  "author": "demo",
  "createdAt": "2026-12-08T10:15:30",
  "tags": ["boot", "java", "spring"],
  "comments": [
    {
      "id": 1,
      "content": "Welcome to the demo!",
      "author": "demo",
      "createdAt": "2026-12-08T10:16:00"
    }
  ]
}
```

`comments` is ordered by `@OrderBy("createdAt ASC")` on `Post.comments`.
`PostController.toDetail` also applies `distinct()`, because the entity graph
that joins two collections (`tags` and `comments`) can repeat a comment once per
tag.

[Open `PostController.java:162`](../../src/main/java/com/example/demo/controller/PostController.java) ·
[Open `Post.java:40`](../../src/main/java/com/example/demo/entity/Post.java)

### Comment (`POST /api/posts/{postId}/comments`)

```json
{
  "id": 7,
  "content": "A REST comment",
  "author": "demo",
  "createdAt": "2026-12-08T10:20:00"
}
```

### User (`GET /api/auth/me`, `GET`/`PUT /api/profile`, `POST /api/auth/register`)

```json
{
  "id": 1,
  "username": "demo",
  "email": "demo@example.com",
  "fullName": "Demo User",
  "bio": ""
}
```

The password hash is never present. When no profile row exists, `fullName` and
`bio` default to empty strings rather than `null`.

[Open `UserResponse.java:23`](../../src/main/java/com/example/demo/dto/UserResponse.java)

## Test contract

The tests assert the HTTP contract directly through `MockMvc`, using
`httpBasic(...)` instead of a session.

| Test | Request | Expected |
| --- | --- | --- |
| `PostApiTest.anonymousRequestIsUnauthorized` | `GET /api/posts`, no credentials | `401` |
| `PostApiTest.listReturnsJsonFeed` | `GET /api/posts` as `demo` | `200`, array with `id`, `title`, `author`, `tags` |
| `PostApiTest.listFiltersByTag` | `GET /api/posts?tag=spring` | `200`, tags contain `spring` |
| `PostApiTest.detailReturnsContentAndComments` | `GET /api/posts/{id}` | `200`, `content` and `comments` present |
| `PostApiTest.missingPostReturnsNotFound` | `GET /api/posts/999999` | `404` |
| `PostApiTest.createReturnsCreatedAndLocation` | `POST /api/posts` with valid body | `201`, `Location` header, echoed title/tags |
| `PostApiTest.invalidBodyReturnsFieldErrors` | `POST /api/posts` with blank title | `400`, `{"title":"Title is required."}` |
| `PostApiTest.overlongTagReturnsFieldError` | `POST /api/posts` with a 51-character tag | `400`, `tags` key present |
| `PostApiTest.authorCanReplacePost` | `PUT /api/posts/{id}` as author | `200`, updated title/tags |
| `PostApiTest.nonAuthorCannotReplacePost` | `PUT /api/posts/{id}` as `other` | `403` |
| `PostApiTest.authorCanDeletePost` | `DELETE /api/posts/{id}` as author, then GET | `204`, then `404` |
| `CommentApiTest.addCommentReturnsCreated` | `POST /api/posts/{id}/comments` | `201`, `Location`, content and author echoed |
| `CommentApiTest.commentOnMissingPostReturnsNotFound` | `POST /api/posts/999999/comments` | `404` |
| `CommentApiTest.authorCanDeleteComment` | `DELETE .../comments/{id}` as author | `204`, comment count drops |
| `CommentApiTest.nonAuthorCannotDeleteComment` | `DELETE .../comments/{id}` as `other` | `403` |
| `AuthApiTest.staticFrontendIsPublicAndApiIsProtected` | `GET /api/auth/me`, no credentials (the API half of the test) | `401` |
| `AuthApiTest.registerReturnsCreatedUser` | `POST /api/auth/register` | `201`, username and full name echoed |
| `AuthApiTest.duplicateRegistrationReturnsConflict` | register existing username | `409`, `{"username":"Username is already taken."}` |
| `AuthApiTest.invalidRegistrationReturnsFieldErrors` | register with blank username and bad email | `400`, both field keys present |
| `AuthApiTest.meReturnsCurrentUser` | `GET /api/auth/me` as `demo` | `200`, username and full name |
| `AuthApiTest.profileCanBeReadAndUpdated` | `GET` then `PUT /api/profile` | both `200`, updated fields echoed |

[Open `PostApiTest.java:56`](../../src/test/java/com/example/demo/controller/PostApiTest.java) ·
[Open `CommentApiTest.java:33`](../../src/test/java/com/example/demo/controller/CommentApiTest.java) ·
[Open `AuthApiTest.java:42`](../../src/test/java/com/example/demo/controller/AuthApiTest.java)

`CommentApiTest.authorCanDeleteComment` flushes and clears the shared
persistence context before re-reading the post, because the test transaction
keeps the same `EntityManager` across MockMvc requests.

## Safety and idempotency in one line

- GET: repeat it freely; it never mutates and returns the same representation
  while the data is unchanged.
- POST: repeating it can create a second row; it answers `201` and a new
  `Location`.
- PUT: repeat it; the final representation is identical.
- DELETE: repeat it; the final state is "gone", even though the second request
  reports `404`.

## Common mistakes

- Using GET to delete or update because it is easy to link to; GET must be safe.
- Using PUT for a partial update. Here PUT expects the complete editable
  representation; omit `title` or `content` and validation returns 400.
- Returning a view name (or `"redirect:..."`) from a REST controller instead of
  a body plus a status code.
- Returning entities from controllers; lazy collections then fail to serialize
  or leak unrelated data. This project maps to records.
- Answering `200` for a create or a delete when the contract is `201` + `Location`
  or `204`.
- Confusing `401` (not authenticated) with `403` (authenticated but not the
  owner).
- Reporting a comment that belongs to another post as `403`; this project
  deliberately reports `404` to avoid disclosing existence.
- Retrying a POST on a network error and creating duplicate rows; retries are
  only safe for GET, PUT, and DELETE.

## 60-second self-check

1. Which HTTP method creates a post, and what two things make its success
   response easy for a client to follow?
2. Why is `PUT /api/posts/{id}` a full replacement rather than a partial update
   in this codebase?
3. Which endpoint returns `204`, and what is in its response body?
4. What does an anonymous request to `/api/posts` return, and why is it not a
   redirect?
5. Why does an overlong single tag produce `400` instead of a database error,
   and where is that check made?
6. What is the difference between the `403` and the `404` case when deleting a
   comment?
7. Which annotation makes every controller method write JSON instead of
   resolving a view, and which controllers use it?
8. Which status code means "the username or email is already taken", and which
   component produces it?
