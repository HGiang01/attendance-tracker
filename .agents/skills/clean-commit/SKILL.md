---
name: clean-commit
description: "Write short, clean git commit messages following Conventional Commits (type(scope): description). Use this skill whenever the user asks to write, suggest, review or fix a commit message, pastes a git diff or list of changed files, mentions commit, git commit, commit message, squash, or asks what to name a commit, even if they do not say conventional commits."
---

# Clean Commit

Write commit messages that are short and describe ONLY what the diff actually changes. Never invent changes, motivations or tests that are not visible in the diff or stated by the user.

## Before writing or reviewing a commit message

1. Always read recent subjects with `git log -20 --format="%s"` and inspect related history with `git log -10 --format="%s" -- <paths>` for the affected files or directories.
2. Compare the diff with similar commits. Follow established type, scope and wording conventions. Use the rules below when there is no relevant precedent. Keep the same recommendation for the same diff unless new evidence warrants a change.
3. Write the entire message in lowercase, including the type, scope, description, body, footer, product names and acronyms. Check the final message for uppercase letters.

## Format

```
<type>(<scope>): <description>

[body — only if the change is complex]

[footer — issue refs / breaking change]
```

## Types

| Type | Use for |
|---|---|
| feat | New feature |
| fix | Bug fix |
| refactor | Restructure code, no behavior change |
| perf | Performance improvement |
| style | Formatting only (whitespace, lint), no logic change |
| test | Add or update tests |
| docs | Documentation only |
| build | Build system, dependencies, package files |
| ci | CI/CD pipeline config |
| chore | Other maintenance (configs, tooling, cleanup) |
| revert | Revert a previous commit |

Security fixes → `fix(security): ...`. Config file changes → `chore(config): ...` or `build` if build-related.

## Header rules

- Scope is optional. Prefer an existing scope for the affected area (`auth`, `api`, `navbar`).
- Description: imperative mood ("add", "fix", "remove" — not "added", "fixes"), no trailing period.
- Header ≤ 72 characters, aim for ~50.
- Be specific: name WHAT changed, not "update code" / "fix bug" / "add information".
- One logical change per commit. If the diff mixes unrelated changes, say so and propose splitting into separate commits, with one message each.

## Body (optional)

Add a body only when the header can't carry enough context (non-obvious reason, multiple related parts, side effects). Otherwise omit it.

- Blank line after the header, wrap at 72 characters.
- Explain what and why, not how. 1–3 short lines or bullets.
- Only facts from the diff or from the user.

## Footer (optional)

- Closes the issue: `fixes #123`, `closes #123`, `resolves #123`
- Reference without closing: `refs #123`
- Breaking change: add `!` after type/scope (`feat(api)!: ...`) and explain the breaking change in the body
- Only add issue numbers the user gave. Never guess them.

## Examples

✅ Good
```
feat(auth): add google oauth login
fix(footer): correct broken privacy policy link
refactor(parser): extract date parsing into helper
docs: add installation steps to readme
```

✅ Good, with body and footer
```
feat(auth): add password reset via email

send a one-time token valid for 15 minutes and add
/reset-password endpoint.

closes #214
```

❌ Bad → why
- `fix: fixed bug` → past tense, not specific
- `docs: add information` → what information?
- `refactor: Changed code` → vague, past tense
- `fix: update mobile nav styling and change USERNAME length` → two unrelated changes, split them

## Output

- Return the commit message in a code block, ready to copy. Nothing else unless needed.
- If the diff needs splitting, list each proposed commit with its files and message.
- If the change is unclear from the input, give the best message and one short question at most.