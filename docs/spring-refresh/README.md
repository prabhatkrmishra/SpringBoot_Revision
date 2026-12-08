# Spring Boot refresh sheets

Short, project-based revision notes for the Spring Boot JPA demo. Each PDF is a
standalone topic sheet with annotations, small code snippets, and links to the
matching project files.

| File | Topic |
| --- | --- |
| `01-spring-boot-core.pdf` | Boot startup, starters, DI/IoC, beans, configuration, request flow |
| `02-jpa-mysql.pdf` | Entities, relationships, repositories, JPQL, transactions, MySQL/H2 |
| `03-spring-security.pdf` | Stateless filter chain, HTTP Basic, BCrypt, `UserDetailsService`, CSRF |
| `04-rest-controllers-and-frontend.pdf` | REST controllers, DTOs, JSON, static HTML/CSS/JS |
| `05-crud-http-apis.pdf` | CRUD matrix, GET/POST/PUT/DELETE snippets, status codes |
| `06-oop-design.pdf` | Encapsulation, abstraction, inheritance, polymorphism, interfaces |
| `07-annotations-keywords.pdf` | Annotation cheat sheet and keyword glossary |

The Markdown sources sit next to the PDFs. Links inside the sheets are relative
to this folder, for example `../../src/main/java/...`; the project root is two
levels up.

## Rebuild

```bash
./docs/spring-refresh/build.sh
```

Requires `pandoc` and a Chrome/Chromium binary. The script generates an HTML
intermediate with Pandoc, prints it to PDF with headless Chrome, and removes the
intermediate.

## Scope note

The demo is a REST API with one static frontend over one service layer. Every
controller is a `@RestController`; there is no server-side template engine.
`src/main/resources/static/index.html` and its CSS/JavaScript call the JSON API
with stateless HTTP Basic authentication (`demo` / `password`). The API provides
full CRUD for posts (GET list and detail, POST, PUT, DELETE) and create/delete
for comments.
