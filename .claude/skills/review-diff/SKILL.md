---
name: review-diff
description: Review all uncommitted changes in a separate read-only agent, against a requirement when one is given.
argument-hint: "[original requirement]"
disable-model-invocation: true
context: fork
agent: requirement-reviewer
allowed-tools: Bash(node "${CLAUDE_SKILL_DIR}/create-diff.mjs")
---

Review the uncommitted changes against the requirement below, quoted verbatim.
If it is empty, no requirement was given: review every change in the diff.

<requirement>
$ARGUMENTS
</requirement>

Diff file and changed files:

!`node "${CLAUDE_SKILL_DIR}/create-diff.mjs"`
