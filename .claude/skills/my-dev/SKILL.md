---
name: my-dev
description: Personal coding preferences and lessons learned, organized by tech stack. Use for any task that writes, edits, reviews or debugs code, and whenever the user says the code was wrong, says they fixed it, or asks you to remember something.
---

# Personal Development Guide

## Before coding
1. Detect the stack from project files (package.json, requirements.txt, pyproject.toml, *.csproj, go.mod, pom.xml, docker-compose.yml).
2. Read `references/general.md`, then only the reference files matching the stacks you will touch.
3. Project rules (AGENTS.md) and existing code conventions override this skill.

## When the user corrects you
Triggers: "that's wrong", "I fixed it", "remember this", or the Vietnamese equivalents.
1. Inspect the change (`git diff`, or re-read the file) and identify what was corrected.
2. Write one short, reusable rule in English: `- When <situation>, do <this> instead of <that>.`
3. Add it under "Lessons" in the matching reference file. Cross-stack rules go in `general.md`.
4. For a new stack, create `references/<stack>.md` with a "Lessons" section.
5. Update an existing rule rather than adding a duplicate or a contradiction.
6. Never store secrets or project-specific data. Project-only rules belong in that project's AGENTS.md.
7. Tell the user which rule you saved and where.
