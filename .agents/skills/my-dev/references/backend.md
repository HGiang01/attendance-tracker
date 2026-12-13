# Backend

## Preferences

## Lessons
- When loading credentials for authentication, use a dedicated service instead of combining authentication with profile management.
- When stored roles already match Spring Security authorities, use authorities and hasAuthority directly instead of adding a ROLE_ prefix.
- When authentication requires a typed JWT subject, reject missing or malformed subjects instead of falling back to another principal type.
- When a workflow spans existing domains, reuse their services and repositories instead of inventing a repository for the workflow.
- When creating records, rely on schema defaults and constraints instead of duplicating them in service code.
- When a required relation is missing from a workflow, model it as pending where appropriate instead of seeding or hardcoding a guessed record.
- When validating required references before an insert, load them by ID and save the entity instead of hiding validation in an INSERT SELECT query.
- When services report business errors, throw concise application exceptions and centralize HTTP error handling instead of parsing database errors in local try/catch blocks.
