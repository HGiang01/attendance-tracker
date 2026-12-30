# Attendance Tracker

An attendance system for DiG Trần Vương, a surveying company whose people work
in the office, in the field and on business trips. Everyone punches in from a
phone, requests are approved online and the monthly timesheet is ready for the
accountant. The interface is in Vietnamese and English.

## Features

**Employees**

- Punch in and out by GPS at the office, or with a photo in the field, on
  business trips and during overtime.
- Send leave, late or early, overtime, field work, business trip and attendance
  correction requests, with a warning when a limit is exceeded.
- Follow each request with instant notifications.
- Review punches, photos and hours by day and by month.

**Managers**

- Approve requests and new accounts. Approved requests update attendance.
- Follow workdays and overtime, and export the monthly timesheet to Excel.
- Manage projects and their shifts.
- Level 2 managers also define request types, limits and approval workflows.

**Administrators**

- Manage accounts, positions and attendance settings.
- Check photo storage and delete the data of past months.
- See who changed what in the audit log.

## Technology

| Part | Built with |
| --- | --- |
| Frontend | React, TypeScript, Vite, Tailwind CSS, shadcn/ui |
| Backend | Java 25, Spring Boot |
| Data | PostgreSQL, Redis |
| Photos and files | Backblaze B2 |

`frontend/` holds the web app and `backend/` the API.

See [Setup and operations](docs/setup.md) to install, configure and test the
project.
