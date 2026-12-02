## Agent skills

### Issue tracker

Issues live in GitHub Issues (via `gh`). See `docs/agents/issue-tracker.md`.

### Triage labels

Default five-label vocabulary (`needs-triage`, `needs-info`, `ready-for-agent`, `ready-for-human`, `wontfix`). See `docs/agents/triage-labels.md`.

### Domain docs

Single-context: one root `GLOSSARY.md` + `docs/adr/`. See `docs/agents/domain.md`.


# Project Rules

Java / Spring Boot project. This file holds only the rules that apply to every task. Language- and framework-specific rules live in skills under `.claude/skills/`.

## Skills

Load the matching skill before writing or changing code in its area:

- `java-conventions`: any Java code; building or running the project
- `spring-boot`: controllers, services, dependency injection, configuration, security, error handling
- `spring-ddd`: prefered Domain Driven Design style (DDD)
- `spring-data-access`: transactions, migrations, queries, repositories
- `java-testing`: writing or fixing unit tests (JUnit 5, AssertJ, Mockito)
- `spring-testing`: web/data slice tests and integration tests

## Behavior

- Understand the task and read the relevant files before changing code; do not guess at structure or APIs.
- Make the smallest change that solves the problem. Do not refactor unrelated code.
- Ask before proceeding when requirements are ambiguous or the impact is significant (new dependency, schema change, public API change).
- Never commit secrets, credentials, tokens, or personal data. Use environment variables or externalized configuration.

## Code Quality

- Prefer clear, readable code over clever code.
- Keep methods short and single-purpose. Avoid deep nesting; use guard clauses.
- Follow SOLID; aim for high cohesion and low coupling.
- No dead code, commented-out code, or leftover debug output.
- Comments explain *why*, not *what*.

## Safety

- Do not delete or overwrite files outside the scope of the task.
- Do not run destructive commands (`rm -rf`, `git reset --hard`, `git push --force`, dropping databases) without explicit confirmation.
- Do not upgrade dependencies unless asked.

## Workflow

1. **Understand**: Read the request and affected code. Identify entry points, callers, and tests.
2. **Plan**: Outline the approach and list the files you expect to touch before editing.
3. **Implement**: Make small, incremental changes. Keep the project compiling after each step.
4. **Verify**: Compile and run relevant tests with the project's build wrapper, then the full suite when done.
5. **Report**: Summarize changes, decisions, and open questions.

- Always run the build before declaring a task complete. If it fails, fix it or report it.
- Keep changes in logical, reviewable units. One concern per change.
- When changing behavior, update any affected documentation.

## Testing

- Add a test only for new or fixed behavior that no existing test covers. Update the existing test when behavior changes.
- For a bug, write the test first. Styling is not behavior.
- Tests must be deterministic, independent, and runnable in any order.
- Cover edge cases: null/empty input, boundaries, error paths, authorization failures.
- Choose the narrowest test type that covers the behavior. Default to unit tests; widen only when the behavior depends on framework wiring, HTTP, or a database.
- Treat coverage as a signal, not a goal. Never write assertion-free tests to inflate numbers.
- Never disable, skip, or delete a failing test to get the build green. Fix the cause or report it.

## Git

- Do not commit, push, or switch branches unless asked.
- If asked to commit, use Conventional Commits (`feat:`, `fix:`, `refactor:`, `test:`, `docs:`).
- Commit messages: imperative mood, subject under 72 characters, explain *why* in the body when not obvious.

## Communication

- At the end of each task, summarize what you changed and why.
- State assumptions explicitly. Flag anything you could not verify or test.

## Agent skills

### Issue tracker

Issues are tracked in GitHub Issues (`Orb1979/reverse-webcam-video`) via the `gh` CLI. See `docs/agents/issue-tracker.md`.

### Triage labels

Default vocabulary: `needs-triage`, `needs-info`, `ready-for-agent`, `ready-for-human`, `wontfix`. See `docs/agents/triage-labels.md`.

### Domain docs

Single-context: one `GLOSSARY.md` and `docs/adr/` at the repo root. See `docs/agents/domain.md`.
