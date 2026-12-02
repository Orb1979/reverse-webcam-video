---
name: java-conventions
description: Java language conventions and build tool usage for this project. Use whenever writing, modifying, reviewing, or refactoring any Java code, and whenever you need to compile, test, or run the project with Maven or Gradle. Covers language-level limits, records, Optional, immutability, resource handling, exception rules, and wrapper-based builds. Apply it even for small Java edits.
---

# Java Conventions

## Language level

- Use the Java version configured in the build file. Do not use newer language features; they will not compile on the project's JDK.

## Data and types

- Prefer `record` for immutable data carriers (DTOs, value objects), when the configured Java version supports records.
- Use `Optional` for return values that may be absent, never for fields or parameters.
- Never return `null` for collections; return empty ones.
- Prefer immutability: `final` fields and unmodifiable collections (`List.of`, `Collections.unmodifiableList`).

## Resources and errors

- Use try-with-resources for anything `AutoCloseable`.
- Use specific exception types. Catch `Exception`/`Throwable` only at a top-level boundary.
- Never swallow exceptions silently: handle, rethrow, or log with context.

## Build tool

Detect the build tool from the project root and use it through its wrapper, so the project's pinned version is used rather than a global install.

| Found | Tool | Compile | Test | Full build |
|---|---|---|---|---|
| `pom.xml` | Maven | `./mvnw compile` | `./mvnw test` | `./mvnw verify` |
| `build.gradle` / `build.gradle.kts` | Gradle | `./gradlew compileJava` | `./gradlew test` | `./gradlew build` |

Prefer the commands the project already documents (README, CI config) if they differ.
