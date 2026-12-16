# Custom Instructions for the AKS Spring Boot API

These instructions guide the AI when working in this Maven project: the multi-tenant REST API behind the `ng` Angular client.

## 1. Stack
- Java 25 (`<java.version>25</java.version>`), Spring Boot 4.2.0, Maven via the wrapper (`./mvnw`, Maven 3.10.0).
- Spring Web MVC, Spring Data JPA (Hibernate), Spring Security with the OAuth2 Resource Server (JWT).
- Flyway for migrations; PostgreSQL at runtime, H2 in tests.
- springdoc-openapi 3.2.1 for the OpenAPI contract.
- Tests: JUnit Jupiter 6.1.3, Mockito 5.24.0, AssertJ, plus `spring-boot-starter-data-jpa-test` and `spring-boot-starter-webmvc-test`. Testcontainers is **not** used — `@SpringBootTest` runs on H2 (see `src/test/resources/application.properties`).

## 2. Commands
- Unit tests: `./mvnw test`
- Single test class: `./mvnw test -Dtest=ClassName`
- Full build and OpenAPI export: `./mvnw verify`
- Start locally: `./mvnw spring-boot:run` (export the environment first, see below)
- No formatter or linter plugin is configured, and there is no `integration-tests` profile — `-Pintegration-tests` does nothing.

`./mvnw verify` starts the application temporarily against an isolated H2 database and writes the spec to `target/generated-sources/openapi.yml`. That file is build output, is not committed, and is consumed by the Angular client in `../ng`.

## 3. Configuration & Environment
- Database and secret configuration comes from environment variables (`POSTGRES_DB`, `POSTGRES_SCHEMA`, `POSTGRES_USER`, `POSTGRES_PASSWORD`, `POSTGRES_MIGRATION_USER`, `POSTGRES_MIGRATION_PASSWORD`, `JWT_SECRET`, `JWT_ISSUER`).
- `.envrc` (gitignored) holds the local values; `.envrc-example` is the tracked template. Spring Boot does not read these files itself, so export them before starting:
  ```sh
  set -a
  . ./.envrc
  set +a
  ./mvnw spring-boot:run
  ```
- `JWT_SECRET` must be a Base64-encoded key of at least 32 bytes (`openssl rand -base64 32`).
- Access tokens are signed with HS256 and expire after 15 minutes; refresh tokens expire after 30 days and are single-use.

## 4. Architecture & Conventions
- Feature-first packages under `de.berckemeyer.j25.aks.<feature>`: `auth`, `tenant`, `tenantuser`, `user`, `role`, `field`, `action`, `todo`, plus `common` and `logging`.
- Each feature holds its entity, `XController`, `XService`, and `XRepository` together; cross-cutting base classes live in `common`.
- Prefer `record` for immutable DTOs and value objects.
- Use constructor injection; never field injection (`@Autowired` on fields).
- Return `Optional<T>` for lookups that may find nothing instead of `null`.
- Annotate service reads and writes with `@Transactional` / `@Transactional(readOnly = true)`.
- Write unit tests for new or changed service/domain logic.

## 5. Tenant Isolation (RLS)
This is the core invariant of the project — preserve it in every change.
- The tenant id comes **only** from the signed JWT (`TenantClaims`). Never accept a tenant id from request parameters, headers, or the body.
- `TenantRlsContext` publishes the tenant to PostgreSQL with `set_config(..., true)` inside the transaction; calling it outside a transaction fails.
- Row-level security is enabled and enforced on `tenant`, `tenantuser`, `field`, `action`, and `todo`. `user` and `role` are global identity/reference tables.
- Two database roles are required: `aks_migrator` (schema owner, runs Flyway) and `aks_app` (runtime role without `SUPERUSER`, `BYPASSRLS`, table ownership, or membership in the migration role). Superusers and `BYPASSRLS` roles bypass RLS.
- `PostgresRlsVerifier` aborts startup when the runtime role or the RLS policies are misconfigured. Do not weaken those checks.
- H2 tests only exercise the shared schema, not PostgreSQL RLS — never treat a green H2 test as proof that tenant isolation works.

## 6. Database Migrations
- Migrations live in `src/main/resources/db/migration/common` (portable, runs everywhere) and `src/main/resources/db/migration/postgresql` (PostgreSQL-only, e.g. RLS).
- Never modify an applied migration; add a new `V<n>__description.sql` instead.
- `spring.jpa.hibernate.ddl-auto=validate` — the schema is owned by Flyway, not by Hibernate. Do not add DDL that Hibernate would need to create.

## 7. API & Security
- Public endpoints: `POST /api/auth/token`, `POST /api/auth/refresh`, and `POST /api/auth/register`. Everything else requires a valid Bearer JWT.
- `POST /api/auth/select-tenant` requires the initial access token from the login response and returns a new tenant-scoped token.
- `/api/tenants/**` requires `ROLE_PLATFORM_ADMIN`; `/api/tenant-users/**` requires `ROLE_TENANT_ADMIN`. See `SecurityConfiguration`.
- Passwords must be at least 12 characters and at most 72 UTF-8 bytes; they are stored as BCrypt hashes. See `PasswordPolicy`.
- Roles are `TENANT_ADMIN` and `MEMBER`. A tenant must always keep at least one admin.
- Role changes only take effect for already-issued JWTs after they expire (at most 15 minutes).
- Keep endpoints and payloads aligned with the generated OpenAPI contract, and update the Bruno collection under `bruno/` when the API changes.

## 8. Boundaries
- Do not edit anything under `target/`, and do not commit `target/generated-sources/openapi.yml`.
- Never commit secrets, credentials, or `.env` / `.envrc` files.
- Never log access or refresh tokens.
- Do not add dependencies or new plugins without asking first.

## 9. Business Requirements
- All functional requirements live in the workspace folder `specs/`: [REQUIREMENTS.md](../../specs/REQUIREMENTS.md) holds the requirements and their checkboxes, [README.md](../../specs/README.md) holds the status overview table.
- The OpenAPI contract this API publishes is generated at `target/generated-sources/openapi.yml` by `./mvnw verify`. It is build output and is not committed.

## 10. Workflow for "Implement requirement #X"
1. In `specs/REQUIREMENTS.md`, read **only** the section `## REQ-00X: ...` — never the whole file.
2. Implement **only the Backend tasks** of that requirement.
3. Confirm the affected endpoints and schemas appear in the freshly generated `target/generated-sources/openapi.yml`.
4. Tick the finished Backend checkboxes (`- [x]`) in `specs/REQUIREMENTS.md`, then update the overview table at the top of `specs/README.md` (row `REQ-00X`). Confirm in the response that these files have been updated."
