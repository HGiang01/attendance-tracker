# Backend

## Preferences

## Lessons
- When loading credentials for authentication, use a dedicated service instead of combining authentication with profile management.
- When stored roles already match Spring Security authorities, use authorities and hasAuthority directly instead of adding a ROLE_ prefix.
- When authentication requires a typed JWT subject, reject missing or malformed subjects instead of falling back to another principal type.
