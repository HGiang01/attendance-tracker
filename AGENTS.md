# Repository Guidelines

- When organizing backend features, follow the project-wide feature-by-package structure in my-dev and give each subdomain its own package (request/limit, attendance/schedule, auth/token) instead of copying one feature such as form. Keep API records together in one dto/ at the feature root instead of splitting them across subpackages. Use type/ for domain enums and internal results such as ProjectTag and WorkflowMatch.

- When creating requests, keep RequestController and RequestService in request/ and API records in request/dto/ instead of a submission package. Read limits with GET and allow every request type to omit evidence.
- When drafting a request, show history-based limit warnings as dates change instead of waiting for approver lookup or blocking submission.
- When injecting backend dependencies, use the full type name in lower camel case (formRepository, userService) and name queries after the data returned instead of using aliases or vague labels like findCatalog.
- When checking form name uniqueness, query the repository before saving in FormService instead of handling form-specific constraints in GlobalExceptionHandler.
- When reporting form business errors, use feature exceptions extending ApplicationException and handle their errorCode in the UI instead of inferring the cause from HTTP status alone.
- When managing forms, expose only /api/v1/forms, use operation-specific DTOs and put queries in repositories instead of adding route aliases or SQL in services.
- When linking requests in the site menu, show one Đơn từ item to /requests and create new requests from the button in that list instead of adding a second menu item.
- When showing pending approval cards, keep only the requester, form, period and place with three equal buttons and open /manager/requests/:id for the reason, approvers and attachments instead of expanding details inside the card.
- When loading projects and shifts for a request, call /projects/options only for forms that need a project instead of reusing /auth/signup-options.
- When choosing request times, use 24-hour selects and prefill from the shift once a date is picked instead of native time inputs. LEAVE, FIELD and BUSINESS_TRIP show dates only. Leave the end time of overtime and late or early requests empty.
- When showing stored request images, render the signed URL of the object key as an image and keep a download link only for PDF files.
- When a request decision navigates to a list, invalidate approvals without refetching instead of loading them twice.
- When asking for confirmation, use frontend/src/components/ui/alert-dialog.tsx (ConfirmDialog in components/shared) instead of window.confirm or alert.
- When opening the manager portal, list the pending approval cards directly under the notifications heading instead of separate count cards.
- When handling approvals, treat request_approvals as one or more approvers per request: return each request once with its approvals, let level 2 decide only after level 1 and approve the request only when every approver has approved.
- When validating requests, allow one pending or approved LATE_EARLY request per day, reject LATE_EARLY that covers the whole shift and overtime that overlaps the planned shift instead of crediting the same time twice.
- When an approved assignment cannot change a day that already has punches, return the date in unchangedDates and warn the approver instead of skipping it silently.
- When overtime falls on a day off, save the work day under the request's project and name its photos after that project instead of the default project.
- When totaling manager workdays, include paid LEAVE days instead of filtering them out by status.
- When a request is approved, update work_days and work_schedules through AttendanceService.applyApprovedRequest and keep recorded punches.
- When a late arrival, early departure or partial leave is approved, add the approved time to work_days.worked_minutes, counting each minute once, instead of moving scheduled times, regrading punches or cancelling slots.
- When a full day of leave is approved, credit app.attendance.required-working-minutes (8 hours) to work_days.worked_minutes only within the form_policy limit and leave the excess at zero with the LEAVE status instead of adding a pay field. Requests approved first use the limit first.
- When an attendance adjustment is approved, add the requested shift time to the recorded time, counting each minute once, instead of keeping only the larger total.
- When overtime is approved, credit the requested hours to work_days.ot_minutes and let the employee punch in and out with photos as evidence instead of calculating overtime from the punches.
- When organizing request approvals, keep the entity and repository in request/approval/ and all approval logic in RequestService, served through /api/v1/requests with request IDs, instead of a separate approval service or endpoint.
- When choosing the approver level, use the approval_level of the first matching approval_steps row instead of assuming every request passes level 1 first.
- When deleting stored files, delete every version by version ID because the Backblaze bucket keeps versions and a plain S3 delete only hides the file.
- When naming stored files, build ASCII names with ImageStorageUtil.buildFileName and put a UUID first instead of last: requests/<uuid>_LateEarly_NguyenVanA_20261130 for requests, attendance/<uuid>_NguyenVanA_20261130_CT_<province> for business trips, _NN_<project> for field work and _TC_<project> for overtime.
- When uploading, deleting or signing stored files, put the logic including transaction cleanup in ImageStorageUtil and store only object keys (requests.attachment_keys) instead of URLs or per-feature storage services.
- When showing the form catalog, render each unique type and name pair as its own card with debounced text search and no category filter and flag missing workflows in red instead of grouping several entries in one card.
- When showing missing workflows on form cards, use a red circled info icon instead of a dot and keep the settings button at the far right when available.
- When labeling form card icons, use frontend/src/components/ui/tooltip.tsx for info, settings, edit and delete instead of custom hints or browser titles.
- When creating or updating a fixed form limit, require value, unit and period together instead of accepting partial limits. Keep description and legal basis optional.
- When measuring form policy days, use DAY based on scheduled shift hours excluding breaks instead of separate calendar and working day units.
- When showing amounts in the request limit notice, round days up to whole days (2.5 becomes 3) and compare the exact values in the backend instead of showing decimal days.
- When entering form policy limits, use direct decimal input instead of min/max controls with small step increments.
- When saving form edits, update the detail cache from the PUT response and refresh the catalog instead of refetching the open form.
- When handling LEAVE, FIELD and BUSINESS_TRIP requests, count calendar days from the first to the last date (1 to 3 is 3 days) and store them from midnight to midnight after the last day through RequestDuration instead of using the time of day.
- When showing request notifications, use RequestNotificationCard (square status icon, form type, one status line, the whole card opens the request) instead of the default toast with an action button.
- When reading the notification stream, treat 60 seconds of silence or a return to the foreground as a dead connection and resume from Last-Event-ID instead of waiting for an error, because phones drop connections silently.
- When a proxy such as a dev tunnel holds the notification stream back, switch to polling the same endpoint with poll=true instead of waiting for the stream.
- When today is a day off or approved leave, show DayOffMessage (square icon, title, date and one message) centered on the page background without a card frame, buttons or links.
- When evaluating workflow durations, use elapsed time from startAt to endAt and 24 hours per day instead of counting shift hours.
- When editing workflow durations, offer minutes, hours and days without a conversion note below the selector and persist decimal hours instead of storing a separate unit.
- When suggesting a new workflow name, prefix the form name with "Quy trình " instead of using the form name alone. Preserve saved workflow names.
- When presenting workflow rules, put the warning below the name, emphasize the first match and level-only rule, and show the summary as unnumbered rows instead of numbered cards.
- When laying out the workflow editor, align both column headings and panels and keep the shared save footer in normal flow below the rules instead of sticking it over the content.
- When sizing form catalog and workflow controls, match the 40 px add button on cards, dialogs and rule editors instead of using compact controls.
- When styling form card buttons, use the theme's default outline hover colors instead of adding a primary border on hover.
- When styling the form details arrow, inherit the button text color instead of applying the primary color.
- When defining form_policy, use form_id as the shared primary key and foreign key to form instead of duplicating type or name. Omit conditions, note and pay fields.

- When exposing request workflows, restrict the portal button, page and API for viewing, creating and editing to level 2 managers instead of giving other managers read-only access.

- When showing punch markers on the main attendance page, use the theme primary fill only for recorded punches and leave unrecorded markers transparent instead of coloring them by grade.
- When showing attendance details on daily and monthly views, share punch labels and colors. Use orange for late arrivals, yellow for early departures, gray for lunch and reserve red for MISSED.
- When returning monthly attendance summaries, calculate durations in the backend and return each interval once instead of duplicating it in per-category hour fields.
- When caching, put @Cacheable directly on service methods whose data rarely changes, register the DTO in CacheConfig and put @CacheEvict on the method that commits the change, instead of adding a cache service or caching changing data. Do not cache methods that check permissions inside their body.
- When documenting the project, keep README.md a short introduction of the project and its features and put installation, configuration and operation details in docs/setup.md.
- When managing positions, let admins add, rename and delete them in /admin/positions, never change the level after creation and refuse to delete a position that any account has, including locked and pending ones.
- When adding or changing a feature that employees or managers use, update the guide page texts in frontend/src/locales/*/guide.json.
- When laying out the guide page, give each role its own section, employees first. On wide screens put the illustration and feature buttons in one row above the role's panel and fill the window without scrolling. On phones stack the features as full-width rows and open the steps below the pressed one instead of squeezing five buttons into a row. Write steps that say what to press, in the words shown on screen, instead of describing features.
## Project Structure

The root `README.md` identifies the attendance-tracker project. The repository is at its initial commit, with no application source, tests, or assets yet. When introducing an application, follow the conventions of the chosen framework and document where contributors can find the entry point, tests, and any static assets.

## Build, Test, and Development Commands

There are currently no build, test, or local startup commands. When adding tooling, update `README.md` with the prerequisites, dependency installation steps, and exact commands contributors should run from the repository root. Explain what each command does and list any required environment variables by name, using placeholders for secrets.

## Coding Style and Naming

- When showing field or business trip photos in account day details, place each photo directly below its punch time inside the existing card instead of using a separate gallery.

- When adding a temporary attendance image upload endpoint, call ImageStorageUtil directly from AttendanceController instead of adding a pass-through method to AttendanceService.

- When writing controllers, keep only mapped endpoint methods and place helper methods outside the controller.
- When adding an account flow such as password reset, keep its logic in AuthService and its endpoints in AuthController instead of creating a separate service or package.
- When creating or clearing refresh cookies, keep the methods in TokenService instead of introducing a separate cookie helper class.

- When routing after login, send ADMIN to /admin and other users with required attendance to / regardless of role, and use the day's work mode for punch behavior.
- When organizing the backend of the admin area, keep one AdminController and one AdminService in admin/ with its DTOs and exceptions, calling other features through their services, instead of spreading admin code over user/management or monthdata. Keep only AuditService in audit/ because other features record changes too.
- When laying out admin pages, fill the full width and height on both desktop and mobile, with rows or columns that stretch, instead of a narrow max-width card with empty space around it.
- When building admin features, let admins manage accounts, settings, storage, month deletion and logs instead of approving requests or editing working hours.
- When checking whether an account is locked, use users.locked_at instead of is_active = false, which also marks pending signups.
- When reviewing signups, let admins decide only those without a manager, including every level 2, instead of those waiting for a chosen manager.
- When changing accounts, requests, forms, workflows, projects, shifts or settings, call AuditService.recordChange in the same transaction and never log passwords, tokens, citizen IDs or coordinates.
- When deleting month data, delete database rows in one transaction and files only after commit, and keep failed keys in stored_file_deletions for a retry.
- When testing month deletion, use a temporary database and a mocked S3 client instead of the dev database or the real bucket.

- When navigating the account calendar, select the last day when moving backward and the first day when moving forward.
- When opening the account calendar, select today in Vietnam, show hours and work mode in each saved day and keep the layout free of transition effects.

- When laying out pages, keep site and manager headers at the full page width with shared gutters and apply any maximum width only to the content below them.
- When sizing attendance and account content, use the shared employee-content container instead of setting different page widths.
- When displaying attendance, use cyan for early arrivals, pink for DEDICATED and emerald green for overtime across personal and manager views.
- When charting early office arrivals, show the entire interval from the actual punch to shift start instead of clipping it or splitting out a waiting period.
- When reporting a DEDICATED checkout at shift end, return and display its zero-second duration instead of omitting the category.
- When exposing monthly attendance for managers, use /attendance/months/{month} instead of adding a staff path segment.
- When exporting the monthly timesheet, mark each day in the VP template (V, C, N, HL, KL and +3H), leave days without enough hours or data blank and leave the total columns empty for the accountant instead of calculating totals or coefficients.
- When laying out manager attendance on desktop, stack filters, totals and chart as three full-width sections with evenly spaced filter and summary columns.
- When filtering manager attendance, omit people with zero regular and overtime hours instead of filtering by credited workdays.
- When naming monthly attendance DTOs, use the AttendanceMonth prefix and describe the result instead of using a staff prefix.

- When checking attendance ownership in Spring Security, reference named parameters such as #userId instead of positional aliases such as #p0.

- When naming attendance queries, follow the existing getUserAttendanceByDate pattern and identify the subject and time period instead of using generic names like getMyMonth.

- When exposing monthly attendance, return only the signed-in user's date, status, worked hours and work mode per day without employee lookup or detailed punch slots.

- When reviewing account activation, display position.name as the job title and keep the system role and work mode separate.

- When routing login and signup, check the current session and redirect authenticated users to their portal before rendering either form.

- When marking past schedules MISSED, include all work modes and punch types with pending, unrecorded punches instead of limiting the update to office checkout.

- When resolving the current attendance schedule, return the selected schedule without modifying it instead of updating punch statuses during selection.

- When explaining attendance statuses, verify their exact names and defaults against the migrations and service code instead of inferring them from labels.

- When defining Spring Data repositories, extend JpaRepository and reuse inherited CRUD methods instead of redeclaring them on Repository.
- When recording attendance across all three work modes, use AttendanceRequest for latitude and longitude and derive the work date and slot on the server instead of using an office-specific DTO or asking the client for the date and sequence.

- When adapting a page to a reference, keep the shared SiteHeader instead of replacing it or changing it without an explicit request.

- When showing attendance, use one punch button and show two slots for office or business trips and four for field work, plus two for approved overtime, instead of displaying four slots for everyone.
- When storing attendance, link each actual punch to a planned work_schedules slot instead of keeping seq or request_id on attendance_events.
- When reading a personal attendance day, create a missing schedule only for today in Vietnam instead of requiring a separate initialization endpoint.
- When indexing work_schedules, keep the active-slot uniqueness constraint instead of adding a separate (work_day_id, scheduled_time) index.
- When retrying location access, preserve the permission message and button position instead of clearing the UI while the request is pending.
- When explaining blocked location access, show the device-specific browser settings path and include Privacy and security on desktop instead of using one generic path.

- When opening attendance, keep OfficeAttendance unmounted until the user has an active LOCATION_PHOTO consent, then request location immediately and offer a direct retry button instead of calling geolocation, Nominatim or the camera first or waiting for shift data.
- When storing consent, add a user_consents row per agreement instead of overwriting earlier rows and offer no withdrawal. Deleting a user deletes their consents.
- When changing consent text, raise the version in both ConsentPurpose and consentVersions so users are asked again instead of editing the text alone.

- When selecting or displaying office checkout, open it at the scheduled end time instead of subtracting the punch grading window.
- When grading office checkout, use DEDICATED from shift end through one punch window and LATE afterward. Leave forgotten punches to the existing scheduler.
- When grading office check-in, open one punch window before shift start, use EARLY through shift start and LATE through one window afterward, then block entry and display MISSED.
- When displaying other attendance milestones, use punchWindowMinutes from useAttendanceSettings to match the backend window and preserve saved grades instead of an environment variable or a hardcoded 30 minutes.
- When checking attendance location, enforce GPS accuracy and the office radius in the frontend only, reading the radius from useAttendanceSettings instead of an environment variable.
- When organizing attendance settings, keep the entity and repository in attendance/setting/ and their logic in AttendanceService, and read the single row with findSettings instead of a hardcoded ID.
- When reading the punch window, grace window or office radius, call AttendanceService.getSettings (attendance_settings) instead of @Value. Keep each day's grace in work_days.grace_window_minutes so setting changes never regrade earlier days.
- When implementing attendance, use AttendanceController, AttendanceService and request/response DTOs instead of splitting the feature by work mode.
- When determining a new work day, apply approved work schedules and use user defaults for unchanged assignments instead of assuming the default mode and shift always apply.

- When presenting account activation requests, group related fields in nested JSON objects and distinct UI sections with a level tag and manager ID instead of a flat list.

- When returning pending accounts, use a dedicated review response with position, level, role, project and shift details instead of exposing the profile update timestamp.

- When rendering pending users, handle missing shift times and related names instead of assuming every response includes the latest profile fields.

- When showing manager request counts, load pending profiles only inside Account Activation instead of fetching the full list for badges.

- When registering field workers, allow only level 0 positions and level 1 managers instead of offering every office position.

- When assigning positions, require attendance for levels 0 and 1 and exempt only level 2. Keep the MANAGER signup role for levels 1 and 2 and gate personal attendance on isAttendanceRequired independently of role.

- When showing signup options, filter managers by the required level internally and explain empty results without displaying position or manager levels.

- When approving or rejecting a signup, delete all pending signups matching its email or citizen ID after applying any activation instead of storing a rejection status.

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

The Git history contains only `first commit`. For future commits, use a short, descriptive subject such as `Document local setup`. In pull requests, summarize what changed and why, describe how you verified it, and link a related issue when one exists. Include screenshots when the change affects a user-facing screen. Using .claude/skills/clean-commit/SKILL.md for commit.

## Personal Skill and Corrections

Use the `my-dev` skill for any coding task. When I correct your code or say I fixed it, follow that skill to record the lesson. Put project-specific rules in the project's root AGENTS.md, not in this file or the skill.
