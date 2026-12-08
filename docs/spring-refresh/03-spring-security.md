---
title: "Spring Security"
subtitle: "Short-term refresh · 3 of 7 · Project-based notes"
---

Spring Security is a chain of servlet filters in front of the application. It
decides who the user is (authentication), what they may do (authorization), and
which requests are allowed through.

This project is REST-only. There is no server-rendered page, no login form, and
no session. The browser loads static HTML/CSS/JS, and the JavaScript calls the
JSON API with HTTP Basic credentials on every request.

## Authentication vs authorization

| Term | Question | In this project |
| --- | --- | --- |
| Authentication | Who are you? | HTTP Basic on every request |
| Authorization | What may you access? | Any authenticated request; ownership checks inside services |
| Principal | The current user object | `Authentication.getName()` is the username |
| Authority | A permission string | `ROLE_USER`, granted by `CustomUserDetailsService` |
| Security context | Where the principal is stored for the request | `SecurityContextHolder` |
| Session | Server-side state between requests | None: `SessionCreationPolicy.STATELESS` |

Authentication and authorization are separate failure modes: authentication
produces **401**, authorization produces **403**.

## One filter chain, one policy

`SecurityConfig` declares exactly **one** `SecurityFilterChain` bean. It has no
`@Order`, no `securityMatcher` split, and therefore no "first matching chain
wins" rule. The same policy applies to every request; only the URL matchers
inside the single chain distinguish public from protected resources.

| Concern | Setting |
| --- | --- |
| Chains | One `SecurityFilterChain`, no `@Order` |
| Authentication | `httpBasic(Customizer.withDefaults())` |
| Session | `SessionCreationPolicy.STATELESS` |
| CSRF | `csrf(AbstractHttpConfigurer::disable)` |
| Login page | None |
| Form login | None |
| Logout endpoint | None |
| Session cookie | None (no `JSESSIONID`) |

Because there is no session, a restart, a load-balanced instance, or a different
node changes nothing for the client: the `Authorization` header is the whole
state.

## Configuration

```java
@Bean
public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
    http
            .authorizeHttpRequests(authorize -> authorize
                    .requestMatchers(
                            "/",
                            "/index.html",
                            "/favicon.ico",
                            "/css/**",
                            "/js/**",
                            "/error"
                    ).permitAll()
                    .requestMatchers(HttpMethod.POST, "/api/auth/register").permitAll()
                    .anyRequest().authenticated()
            )
            .httpBasic(Customizer.withDefaults())
            .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .csrf(AbstractHttpConfigurer::disable);

    return http.build();
}
```

[Open `SecurityConfig.java:53`](../../src/main/java/com/example/demo/config/SecurityConfig.java)

| Rule | Effect |
| --- | --- |
| `requestMatchers("/", "/index.html", ...)` | The static shell and its assets are public |
| `POST /api/auth/register` | Registration is the only public API call |
| `anyRequest().authenticated()` | Every other request, including reads, needs credentials |
| `httpBasic(...)` | Reads `Authorization: Basic ...` and opens a 401 challenge |
| `STATELESS` | Never creates or reads an HTTP session |
| `csrf(...disable)` | No CSRF token filter, because no cookie carries authority |

`/` and `/index.html` must be public or the browser cannot load the application
at all. `/css/**` and `/js/**` must be public too, otherwise the HTML loads but
the styles and scripts return 401. `/error` is public so the container's error
dispatch is not itself rejected. `POST /api/auth/register` is public because a
new user has no credentials yet; every other endpoint, including `GET` on the
same path, still requires authentication.

This is the Spring Security 7 lambda DSL. The old
`WebSecurityConfigurerAdapter`, `antMatchers`, `authorizeRequests`, and `.and()`
style is gone.

## Filter chain order

```text
Request
  → SecurityFilterChain
      → SecurityContextHolderFilter
      → BasicAuthenticationFilter
      → AnonymousAuthenticationFilter
      → ExceptionTranslationFilter
      → AuthorizationFilter
  → DispatcherServlet
```

The conceptual order is what makes the design work:

- `SecurityContextHolderFilter` establishes an empty per-request context and
  clears it afterwards. Statelessness means it never loads a saved context.
- `BasicAuthenticationFilter` decodes the header, asks the
  `AuthenticationManager` to verify the credentials, and puts the resulting
  `Authentication` into the context. On failure it calls the entry point
  directly, so the request never reaches a controller.
- `AnonymousAuthenticationFilter` fills in an anonymous token when no
  credentials were supplied, so downstream code never sees `null`.
- `ExceptionTranslationFilter` wraps the rest of the chain. It converts an
  authentication failure into the 401 challenge and an authorization denial
  into 403.
- `AuthorizationFilter` runs last, immediately before MVC, and applies
  `permitAll` / `authenticated`. Rejection happens before any controller or
  transaction work starts.

CSRF is disabled, so no token filter runs. Form login is not configured, so no
username/password form filter is installed. Nothing emits `JSESSIONID`, because
the policy is `STATELESS`. A failure in the chain produces a 401/403 response,
not a controller exception.

## How Basic authentication resolves a user

1. The client sends `Authorization: Basic base64(username:password)`.
2. `BasicAuthenticationFilter` decodes it and creates an unauthenticated token.
3. The `AuthenticationManager` delegates to a `DaoAuthenticationProvider`
   (auto-configured because a `UserDetailsService` and a `PasswordEncoder` bean
   exist).
4. `CustomUserDetailsService.loadUserByUsername` reads the `users` table and
   returns a `UserDetails` carrying the stored BCrypt hash and `ROLE_USER`.
5. `DaoAuthenticationProvider` compares the submitted raw password with that
   hash using the `PasswordEncoder`. It never compares strings with `equals`.
6. On success the `Authentication` is stored in the `SecurityContextHolder` for
   the duration of the request. On failure the entry point returns 401 with a
   `WWW-Authenticate: Basic` header.

There is no "login" request. The first API call is the login; a bad password is
just a 401 on that call.

## UserDetails adapter

```java
@Service
public class CustomUserDetailsService implements UserDetailsService {

    @Override
    public UserDetails loadUserByUsername(String username) throws UsernameNotFoundException {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new UsernameNotFoundException("User not found: " + username));

        return org.springframework.security.core.userdetails.User.withUsername(user.getUsername())
                .password(user.getPassword())
                .roles("USER")
                .build();
    }
}
```

[Open `CustomUserDetailsService.java:19`](../../src/main/java/com/example/demo/auth/CustomUserDetailsService.java)

- `UserDetailsService` is the interface Spring Security asks for a user.
- `UserDetails` is the object it receives: username, password hash, authorities,
  and account flags.
- The application entity is also called `User`, so the security class is written
  with its fully qualified name to avoid the clash.
- `.roles("USER")` adds the `ROLE_USER` authority. `.authorities("...")` would
  use the string exactly as written.
- `UsernameNotFoundException` becomes a failed authentication; the response does
  not reveal whether the username or the password was wrong.

## Password hashing

```java
@Bean
public PasswordEncoder passwordEncoder() {
    return new BCryptPasswordEncoder();
}
```

[Open `SecurityConfig.java:36`](../../src/main/java/com/example/demo/config/SecurityConfig.java)

Registration stores `passwordEncoder.encode(rawPassword)`; authentication
compares with `matches(raw, storedHash)`. BCrypt is salted and deliberately slow.
Never store or log the raw password, and never compare hashes with `equals`.

`UserServiceImpl.register` hashes the password at
[`UserServiceImpl.java:59`](../../src/main/java/com/example/demo/service/UserServiceImpl.java).
The same encoder bean is injected there and used by `DaoAuthenticationProvider`,
so registration and login can never drift apart.

## Why CSRF is disabled

CSRF is an attack where a **third-party site** causes the victim's browser to
send a state-changing request, and the browser attaches the victim's authority
automatically. That automatic attachment is the whole premise: a cookie
(`JSESSIONID`) is sent by the browser because it belongs to the target origin,
whether or not the user intended the request.

In this application:

- Authority travels in an explicit `Authorization: Basic ...` header that the
  page's JavaScript sets. A cross-site `<form>`, `<img>`, or `fetch` does not
  attach that header.
- The server creates no session and issues no session cookie, so there is no
  ambient credential for a forged request to ride on.
- Every request is self-describing: missing or wrong credentials simply produce
  401, and a cross-site page cannot read or set the header. (A browser may
  optionally cache Basic credentials after a challenge; that ambient edge case
  is one more reason this remains a demo-only setup.)

Therefore `csrf(AbstractHttpConfigurer::disable)` removes a filter that would
otherwise reject every POST/PUT/DELETE for lacking a token that has nowhere to
be stored. The reasoning is specific to explicit, per-request credentials.

> This reasoning would **not** apply to cookie authentication. If this app ever
> switched to a session cookie or an auth cookie, the browser would attach it
> automatically and CSRF protection would have to be re-enabled (token or
> `SameSite` cookie strategy). Disabling CSRF is safe here because of stateless
> Basic auth, not because the API is "REST".

## 401 vs 403

| Situation | Who decides | Status |
| --- | --- | --- |
| No `Authorization` header | `AuthorizationFilter` → `ExceptionTranslationFilter` → Basic entry point | **401** + `WWW-Authenticate` |
| Malformed header or wrong password | `BasicAuthenticationFilter` → entry point | **401** + `WWW-Authenticate` |
| Valid credentials, not the author | Service throws a `@ResponseStatus(FORBIDDEN)` exception | **403** |
| Duplicate username/email on registration | `ApiExceptionHandler` | **409** |
| Invalid registration body | `ApiExceptionHandler` / bean validation | **400** |

The split is deliberate: 401 means "I do not know who you are"; 403 means "I
know who you are, and you may not do this". A client that receives 401 should
re-prompt for credentials; a client that receives 403 should not, because the
same credentials will keep failing.

### Ownership rules

Authentication only proves identity. Ownership is enforced in the service layer,
because it needs the loaded entity:

- Post update/delete calls `requireAuthor`, which compares
  `post.getAuthor().getUsername()` with the authenticated username and throws
  `ForbiddenPostOperationException` on a mismatch
  ([`PostServiceImpl.java:129`](../../src/main/java/com/example/demo/service/PostServiceImpl.java)).
- Comment deletion checks that the comment belongs to the URL's post (otherwise
  404) and that its author matches the caller, otherwise it throws
  `ForbiddenCommentOperationException`
  ([`CommentServiceImpl.java:62`](../../src/main/java/com/example/demo/service/CommentServiceImpl.java)).
- Both exceptions are annotated `@ResponseStatus(HttpStatus.FORBIDDEN)`, so MVC
  renders 403 without an explicit handler. The authenticated stranger is a real
  principal; only the operation is denied.

There are no role-based URL rules. `ROLE_USER` exists so the principal has an
authority, but every rule here is "authenticated" plus per-resource ownership.
Role rules would be added with `hasRole("ADMIN")` in the same matcher block.

### Registration errors

`AuthController.register` is public and validated with `@Valid`
([`AuthController.java:45`](../../src/main/java/com/example/demo/controller/AuthController.java)).
Two outcomes are handled centrally by `ApiExceptionHandler`:

- `MethodArgumentNotValidException` → **400** with a field-to-message map
  ([`ApiExceptionHandler.java:28`](../../src/main/java/com/example/demo/controller/api/ApiExceptionHandler.java)).
- `DuplicateUserException` → **409** with the conflicting field
  ([`ApiExceptionHandler.java:56`](../../src/main/java/com/example/demo/controller/api/ApiExceptionHandler.java)).
  A concurrent unique-constraint race is also mapped to 409.

These are application-level responses, not security-filter responses. That is
why a public endpoint can still return 400/409 without any credentials.

## Calling the API with Basic auth

`demo:password` in Base64 is `ZGVtbzpwYXNzd29yZA==`:

```bash
# -u builds the same header for you
curl -i -u demo:password http://localhost:8080/api/posts

# The explicit form, useful for understanding what the browser does
curl -i -H 'Authorization: Basic ZGVtbzpwYXNzd29yZA==' \
  http://localhost:8080/api/posts

curl -i -u demo:password -X POST http://localhost:8080/api/posts \
  -H 'Content-Type: application/json' \
  -d '{"title":"API post","content":"Created over HTTP","tags":"api, rest"}'
```

- The first two calls are equivalent and return the feed as JSON (an optional
  `?tag=spring` filters it).
- The POST returns **201 Created** with a `Location` header.
- With no header, the response is **401** plus
  `WWW-Authenticate: Basic realm="Realm"`.
- There is no login step and no `JSESSIONID`; every request carries the
  credentials again.

Registration needs no header:

```bash
curl -i -X POST http://localhost:8080/api/auth/register \
  -H 'Content-Type: application/json' \
  -d '{"username":"newuser","email":"new@example.com","fullName":"New User","password":"secret123"}'
```

`GET /api/auth/me` is protected and echoes the current account; the controller
receives the principal as an `Authentication` argument
([`AuthController.java:57`](../../src/main/java/com/example/demo/controller/AuthController.java)).

## Frontend token handling

The static frontend has no server session to rely on, so it builds the Basic
token in JavaScript and keeps it for the tab:

- `makeBasicToken` UTF-8-encodes `username:password` and Base64-encodes it
  ([`app.js:163`](../../src/main/resources/static/js/app.js)).
- The token is stored in `sessionStorage` under `authToken`
  ([`app.js:183`](../../src/main/resources/static/js/app.js)).
- `apiFetch` adds `Authorization: Basic <token>` to every API call
  ([`app.js:215`](../../src/main/resources/static/js/app.js)).
- A 401 clears the token and shows the sign-in panel again; credentials live
  only in the tab and there is no server-side state to destroy.

> **Demo caveat.** Base64 is encoding, not encryption, and `sessionStorage` is
> readable by any script on the page. This is acceptable for a local demo, not
> for production. A real application should use HTTPS, short-lived tokens (or
> an opaque server-side token with revocation), and — if cookies are used —
> `Secure`, `HttpOnly`, `SameSite` cookies plus CSRF protection. Basic
> credentials should never be replayed indefinitely over plain HTTP.

## Testing security

The API tests boot the full context and the real filter chain:

```java
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
abstract class ApiTestSupport {
    protected static final String DEMO = "demo";
    protected static final String DEMO_PASSWORD = "password";
}
```

[Open `ApiTestSupport.java:20`](../../src/test/java/com/example/demo/controller/ApiTestSupport.java)

They use the `httpBasic(...)` request post-processor, which sets the header for
that one request. No session is created and there is no `csrf()` call anywhere,
because the chain is stateless.

| Behaviour | Test |
| --- | --- |
| Anonymous API request → 401 | [`PostApiTest.java:56`](../../src/test/java/com/example/demo/controller/PostApiTest.java) |
| `GET /index.html` → 200, `GET /api/auth/me` → 401 | [`AuthApiTest.java:27`](../../src/test/java/com/example/demo/controller/AuthApiTest.java) |
| Registration → 201 | [`AuthApiTest.java:42`](../../src/test/java/com/example/demo/controller/AuthApiTest.java) |
| Duplicate registration → 409 | [`AuthApiTest.java:60`](../../src/test/java/com/example/demo/controller/AuthApiTest.java) |
| Invalid registration → 400 | [`AuthApiTest.java:77`](../../src/test/java/com/example/demo/controller/AuthApiTest.java) |
| Author deletes own comment → 204 | [`CommentApiTest.java:68`](../../src/test/java/com/example/demo/controller/CommentApiTest.java) |
| Non-author deletes comment → 403 | [`CommentApiTest.java:92`](../../src/test/java/com/example/demo/controller/CommentApiTest.java) |
| Non-author replaces post → 403 | [`PostApiTest.java:195`](../../src/test/java/com/example/demo/controller/PostApiTest.java) |

```java
mockMvc.perform(get("/api/posts"))
        .andExpect(status().isUnauthorized());

mockMvc.perform(delete("/api/posts/" + postId + "/comments/" + commentId)
                .with(httpBasic("other", DEMO_PASSWORD)))
        .andExpect(status().isForbidden());
```

A wrong password takes the same path as a missing header: the entry point
returns 401 before the controller runs. The current suite proves the 401 entry
point with an anonymous request but does not assert a bad-password request
explicitly; adding
`get("/api/posts").with(httpBasic("demo", "wrong-password"))` would close that
gap. A wrong-password test must not expect 403 — authentication never succeeded.

The 403 tests are the important ones: they prove the request was authenticated
(the second user exists and the password is correct) and that authorization,
not authentication, rejected it.

## Keywords to recognize

| Keyword | Meaning |
| --- | --- |
| Filter chain | Ordered servlet filters that implement security |
| Security context | Per-request holder for the authenticated principal |
| Principal | The current user, usually a `UserDetails` |
| Authority | A permission string such as `ROLE_USER` |
| `BasicAuthenticationFilter` | Decodes the `Authorization: Basic` header and authenticates it |
| `DaoAuthenticationProvider` | Compares the submitted password with the stored hash via `UserDetailsService` + `PasswordEncoder` |
| Authentication entry point | What happens when credentials are missing or bad; here a 401 challenge |
| `WWW-Authenticate` | Response header that asks the client for Basic credentials |
| CSRF | Cross-site request forgery; relevant when a cookie carries authority |
| BCrypt | Adaptive password hash with a salt and cost factor |
| Stateless | No session is created; each request must authenticate itself |
| Ownership check | Service-level rule that the authenticated user is the resource author |
| 401 Unauthorized | Authentication missing or failed |
| 403 Forbidden | Authenticated but not allowed |

## 60-second self-check

1. How many `SecurityFilterChain` beans exist, and what replaces the old
   `@Order` / `securityMatcher` split?
2. Which requests are public, and why must `/css/**` and `/js/**` be among them?
3. Why is CSRF disabled here, and why would that choice be wrong with cookie
   authentication?
4. Which filter reads the `Authorization` header, and which component compares
   the password with the BCrypt hash?
5. How does `CustomUserDetailsService` turn a row in `users` into `ROLE_USER`?
6. What is the difference between a 401 and a 403 in this API, and which layer
   produces each?
7. Where are post and comment ownership rules enforced, and why not in
   `SecurityConfig`?
8. What exactly is Base64 `ZGVtbzpwYXNzd29yZA==`, and why is storing it in
   `sessionStorage` only acceptable for a demo?
