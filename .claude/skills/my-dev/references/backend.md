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
    ├── type/                     # optional domain enums, value types and internal results
    └── exception/
```

## Preferences
- Dependency direction: controller -> service -> repository. Never skip a layer.
- Controllers return ResponseEntity with DTO records or Void, never entities.
- A feature may call another feature's **service**, never its repository.
- Put code in `common/` only if 2+ features use it.
- Tests mirror the main package. Service = unit (Mockito), controller = `@WebMvcTest`.
- Config via `application.yml` + env vars. No hardcoded secrets.

## Lessons
- When organizing a feature, reserve dto/ for API contracts such as Create<Feature>Request, Update<Feature>Request and <Feature>Response. Use type/ only when the feature has domain types or internal results to separate from its API.
- When injecting dependencies, use the full type name in lower camel case, such as userService and formRepository.
- When defining REST controllers, use one plural resource path, keep only mapped operations and order corresponding service methods consistently before private helpers.
- When writing repository queries, name methods for the data returned, place each parameter on its own line for multiline signatures and keep SQL and search pattern escaping in the repository. Prefer Spring Data escape() for literal LIKE searches.
- When processing images, isolate format-specific logic in helper methods and release temporary caches and resources on both success and failure instead of relying on garbage collection for cleanup.
- When building an area for one role that spans several features, put it in one package with a single controller and service that call the other features' services instead of adding a small controller and service per function.
- When naming classes, methods and variables, state what they hold or do (oldAssignment, monthsByPhotoKey, UndeletedFilesResponse) instead of vague names like previous, data, file or management.
- When running a job at startup and on a schedule, enable scheduling in application configuration and use separate handlers calling a transactional service or repository instead of combining triggers and transactions on one method.
- When defining records or DTOs used by a service, place them in separate feature files instead of declaring them inside the service.
- When testing time-dependent calculations, pass the timestamp to the calculation instead of adding a feature-specific Spring configuration solely for tests.
- When editing an unapplied migration for empty tables, change the schema and constraints directly instead of adding archives or data backfills.
- When writing test seeds, insert only the requested records and required dependencies instead of creating extra accounts or reference data.
- When a child entity needs an independent lookup, query its repository through its service instead of loading the parent's entire collection.
- When create and update follow different rules, make each service flow explicit instead of hiding both behind a generic apply method.
- When loading credentials for authentication, use a dedicated service instead of combining authentication with profile management.
- When securing business operations, enable method security and use @PreAuthorize on services with hasRole for unprefixed roles and hasAuthority for permissions instead of duplicating checks in controllers.
- When authentication requires a typed JWT subject, reject missing or malformed subjects instead of falling back to another principal type.
- When a workflow spans existing domains, reuse their services and repositories instead of inventing a repository for the workflow.
- When creating records, rely on schema defaults and constraints instead of duplicating them in service code.
- When a required relation is missing from a workflow, model it as pending where appropriate instead of seeding or hardcoding a guessed record.
- When validating required references before an insert, load them by ID and save the entity instead of hiding validation in an INSERT SELECT query.
- When reporting business errors, define exceptions in the owning feature's exception package and centralize HTTP handling instead of constructing generic errors in services or controllers.
- When binding repository query arguments, use explicit @Param names instead of relying on compiler parameter metadata.
- When returning HTTP responses, use ResponseEntity consistently instead of mixing wrapped responses with bare DTOs or lists.
- When checking another feature's data, call its service instead of querying its tables from the caller's repository.
 - When securing Spring MVC endpoints, permit internal ERROR dispatches instead of letting authentication failures mask the original HTTP error.
- When adding a schema field, follow existing DTO naming and update only endpoints that need it instead of expanding unrelated API contracts.
- When writing repository queries, use complete readable query blocks instead of concatenating shared query fragments.
- When a public workflow needs data from a protected feature, request minimal options through its service instead of exposing the full feature endpoint.
- When a create endpoint accepts an optional file, expose one multipart endpoint instead of separate JSON and multipart versions of the same operation.
