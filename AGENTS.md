# AGENTS.md

## Stack
- Java 25, Spring Boot 4.x, Maven (`./mvnw`)
- JUnit 6, Mockito, Testcontainers

## Commands
- Full build & unit tests: `./mvnw test`
- Single test class: `./mvnw test -Dtest=ClassName`
- Integration tests: `./mvnw verify -Pintegration-tests`
- Formatting/lint check: `./mvnw spotless:check`

## Architecture & Conventions
- Prefer `record` for immutable DTOs and value objects.
- Use constructor injection; avoid field injection (`@Autowired` on fields).
- Return `Optional<T>` for lookups that may find nothing instead of `null` where practical.
- Write unit tests for new or changed service/domain logic.

## Boundaries
- Do not edit files under `target/` or existing Flyway/Liquibase migration scripts.
- Never commit secrets, credentials, or `.env` files.
