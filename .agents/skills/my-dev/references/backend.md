# Backend

## Structure (feature-by-package) Spring Boot

```
backend/src/main/java/<base package>/
├── <App>Application.java
├── common/                  # cross-cutting only, no business logic
│   ├── config/
│   ├── exception/           # GlobalExceptionHandler, base exceptions
│   └── util/
└── <feature>/               # e.g. user, project, schedule, request
    ├── <Feature>.java            # JPA entity
    ├── <Feature>Controller.java  # HTTP only: validate, call service, map response
    ├── <Feature>Service.java     # business logic + @Transactional
    ├── <Feature>Repository.java
    ├── dto/                      # request/response records
    └── exception/
```

## Preferences
- Dependency direction: controller -> service -> repository. Never skip a layer.
- Controllers return DTOs (records), never entities.
- A feature may call another feature's **service**, never its repository.
- Put code in `common/` only if 2+ features use it.
- Tests mirror the main package. Service = unit (Mockito), controller = `@WebMvcTest`.
- Config via `application.yml` + env vars. No hardcoded secrets.

## Lessons
- When loading credentials for authentication, use a dedicated service instead of combining authentication with profile management.
- When stored roles already match Spring Security authorities, use authorities and hasAuthority directly instead of adding a ROLE_ prefix.
- When authentication requires a typed JWT subject, reject missing or malformed subjects instead of falling back to another principal type.
- When a workflow spans existing domains, reuse their services and repositories instead of inventing a repository for the workflow.
- When creating records, rely on schema defaults and constraints instead of duplicating them in service code.
- When a required relation is missing from a workflow, model it as pending where appropriate instead of seeding or hardcoding a guessed record.
- When validating required references before an insert, load them by ID and save the entity instead of hiding validation in an INSERT SELECT query.
- When services report business errors, throw concise application exceptions and centralize HTTP error handling instead of parsing database errors in local try/catch blocks.
 - When securing Spring MVC endpoints, permit internal ERROR dispatches instead of letting authentication failures mask the original HTTP error.
