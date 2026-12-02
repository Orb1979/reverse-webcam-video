---
name: spring-testing
description: Spring Boot test slices and integration tests: @WebMvcTest with MockMvc, @MockitoBean, data-layer slice tests, and @SpringBootTest. Use when testing controllers, request validation, error handling, repositories or queries, or end-to-end flows that depend on Spring wiring, HTTP, or a database.
---

# Spring Boot Testing

Start with a plain unit test (see `java-testing`). Widen to one of the types below only when the behavior depends on Spring wiring, HTTP, or a database.

## Web slice

- Use `@WebMvcTest` + `MockMvc` for controllers, validation, and error handling.
- Mock services with `@MockitoBean` (`@MockBean` before Spring Boot 3.4).

## Data slice

- Use the slice test that matches the project's persistence technology for repositories and queries. Check what existing tests use; do not assume JPA.

## Integration

- Use `@SpringBootTest` for critical end-to-end flows only. They are slow; do not use them for logic a unit or slice test can verify.
- Name these classes `<ClassName>IT`.
