# Repository Guidelines

## Project Structure

The root `README.md` identifies the attendance-tracker project. The repository is at its initial commit, with no application source, tests, or assets yet. When introducing an application, follow the conventions of the chosen framework and document where contributors can find the entry point, tests, and any static assets.

## Build, Test, and Development Commands

There are currently no build, test, or local startup commands. When adding tooling, update `README.md` with the prerequisites, dependency installation steps, and exact commands contributors should run from the repository root. Explain what each command does and list any required environment variables by name, using placeholders for secrets.

## Coding Style and Naming

- When filtering projects, combine the search keyword with one status tag at a time instead of accepting multiple selected statuses.

- When searching Vietnamese text, use PostgreSQL `unaccent` on both the field and keyword with `ILIKE` instead of maintaining manual accent mappings.

- When replacing project shifts, classify incoming shifts into shiftsToAdd and shiftsToUpdate first, then collect existing shifts whose IDs are absent into shiftsToRemove before applying changes. Require at least one shift in the final list.

- When updating project shifts, identify existing shifts by ID and treat entries without an ID as new instead of matching by name.

- When managing project shifts, keep their lifecycle in ProjectService instead of adding unused shift helpers to AttendanceService.

- When updating a project, check once for any recorded attendance in the project before changing its fields or shifts instead of comparing individual shifts.

- When looking up the default shift during signup, call ShiftRepository directly from UserService instead of adding a pass-through query service.
- When endpoints have different access requirements, specify permissions per operation instead of imposing a single role on the whole service.

- When defining JPA entities, keep only mapped fields, annotations and Lombok accessors instead of writing methods inside entity classes.
- When assigning entity relationships and derived fields, set them explicitly in the service instead of using JPA lifecycle listeners.
- When displaying notifications, import `toast` and `Toaster` from `@/components/ui/sonner` instead of importing directly from `sonner`.

Use descriptive file and symbol names that reflect their purpose. Match adjacent files once a pattern exists. If you introduce a language or framework, use its standard naming and indentation conventions. Document any formatter or linter alongside the commands for running it.

## Testing

The repository has no test framework, test naming convention, or coverage threshold yet. When adding behavior, add tests for the expected result and relevant edge cases. Follow the chosen framework’s test discovery conventions and document how to run the suite. For documentation-only changes, review the rendered Markdown and run `git diff --check HEAD` for whitespace errors after staging any new files.

## Commits and Pull Requests

The Git history contains only `first commit`. For future commits, use a short, descriptive subject such as `Document local setup`. In pull requests, summarize what changed and why, describe how you verified it, and link a related issue when one exists. Include screenshots when the change affects a user-facing screen. Using .agents/skills/clean-commit/SKILL.md for commit.

## Personal Skill and Corrections

Use the `my-dev` skill for any coding task. When I correct your code or say I fixed it, follow that skill to record the lesson. Put project-specific rules in the project's root AGENTS.md, not in this file or the skill.
