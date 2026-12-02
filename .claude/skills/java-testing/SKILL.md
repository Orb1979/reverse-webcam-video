---
name: java-testing
description: Unit testing conventions for Java with JUnit 5, AssertJ, and Mockito: tools, test structure, naming, Arrange-Act-Assert, parameterized tests, and mocking collaborators. Use whenever writing, fixing, or reviewing Java tests, or when adding tests for a behavior change or bug fix.
---

# Java Unit Testing

General testing principles (when a change needs a test, determinism, never skipping failing tests) are in `CLAUDE.md`. This skill covers the Java mechanics.

## Tools

- JUnit 5 for tests, AssertJ for assertions, Mockito for mocks.

## Unit tests

- No Spring context. Test one class at a time with collaborators mocked (`@ExtendWith(MockitoExtension.class)`, `@Mock` / `@InjectMocks`).
- Use for service and domain logic. For controllers, repositories, or full flows, see the `spring-testing` skill.

## Structure and naming

- Mirror the production package structure under `src/test/java`.
- Name classes `<ClassName>Test` for unit and slice tests, `<ClassName>IT` for integration tests.
- Name methods after behavior (`shouldReturnNotFound_whenOrderDoesNotExist`) or use `@DisplayName`.
- Use Arrange-Act-Assert (Given-When-Then) with a blank line between sections.
- Keep one logical assertion focus per test. Use `@ParameterizedTest` for input variations.
