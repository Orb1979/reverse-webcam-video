---
name: spring-boot
description: Spring Boot application structure and conventions: controller/service/repository layering, constructor injection, REST controllers and HTTP status codes, request validation, centralized error handling with ProblemDetail, externalized configuration, security, caching, async, and OpenAPI docs. Use whenever creating or modifying Spring components, endpoints, configuration, or security setup, even for small changes.
---

# Spring Boot Conventions

## Layering

- Organize code into controllers, services, repositories, models, and configurations.
- Flow is **Controller -> Service -> Repository**. Controllers never access repositories directly.
- Business logic lives in services (or the domain model), never in controllers or repositories.
- Never expose domain or persistence models through the API; map to DTOs at the boundary.

## Dependency injection

- Use **constructor injection**, never field injection (`@Autowired` on fields).
- Dependencies are `private final`. A single constructor does not need `@Autowired`.
- Use stereotypes appropriately (`@RestController`, `@Service`, `@Repository`, `@Configuration`, `@Component`) and let Spring manage bean lifecycles.

## REST controllers

- Keep controllers thin: validate input, delegate to a service, return a response.
- Use correct HTTP verbs and status codes: `201` + `Location` for creation, `204` for empty success, `404` for missing, `409` for conflict, `400`/`422` for validation errors.
- Validate request DTOs with `@Valid` / `@Validated` and Jakarta Bean Validation (custom validators where needed).
- Use `ResponseEntity` only when you need to control status or headers; otherwise use `@ResponseStatus`.
- Handle errors centrally with `@RestControllerAdvice` and `@ExceptionHandler`. Return a consistent error body (prefer RFC 7807 `ProblemDetail` on Spring Boot 3+). Never leak stack traces or internal messages.

## Configuration

- Use Spring Boot starters and auto-configuration.
- Use `application.properties` or `application.yml`, with Spring Profiles for environment-specific settings (dev, test, prod).
- Use `@ConfigurationProperties` for type-safe configuration.

## Other

- Use Springdoc OpenAPI for API documentation.
