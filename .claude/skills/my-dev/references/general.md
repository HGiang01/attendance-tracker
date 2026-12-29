# General

## Preferences

## Lessons
- When naming variables and methods, use domain terms and a verb that states the result (findMatchingWorkflow, savePendingApproval, toPreviewRequest) instead of vague names like resolve or validate for methods that do several things.
- When using unfamiliar APIs, prefer explicit types and short English comments explaining non-obvious steps and return values instead of leaving their intent implicit.
- When writing multi-step methods, separate setup, condition blocks and final returns with blank lines and use descriptive variables instead of packing logic into nested calls or ternaries.
- When writing commit messages, leave out co-author and AI attribution trailers and write any body as `- message` bullets instead of prose.
- When refactoring a service, keep the main flow readable top to bottom in one method and extract only logic shared by several callers or a substantial rule block instead of splitting it into many one-use helpers.
- When calling code that can fail, let the exception reach the shared error handler instead of adding try/catch, unless the code can recover, must clean up or has no other way to handle a checked exception.
