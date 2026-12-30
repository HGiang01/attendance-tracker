# Setup and operations

The frontend is a React and TypeScript app built with Vite and shadcn/ui.
The entry point is `frontend/src/main.tsx`. Static assets are in
`frontend/public/` and `frontend/src/assets/`.

Use Node.js 26 and npm. Run these commands from the repository root.

| Command | Purpose |
| --- | --- |
| `npm --prefix frontend ci` | Install the dependencies from the lockfile. |
| `npm --prefix frontend run dev` | Start the Vite development server. |
| `npm --prefix frontend run build` | Check TypeScript and build the app into `frontend/dist/`. |
| `npm --prefix frontend run preview` | Serve the production build locally. |
| `npm --prefix frontend run lint` | Run ESLint. |
| `npm --prefix frontend run format` | Format TypeScript files with Prettier. |

## Open the dev app on a phone

Start the backend on port 8080 and the frontend. In VS Code open the Ports
panel, forward port 5173 and open the HTTPS address on the phone. Vite passes
`/api` to the backend, so do not forward port 8080. Keep the port visibility
Private and sign in on the phone with the same account as VS Code.

## Attendance

Vite reads the `.env` file in the repository root, like the backend and Docker
Compose. Only names starting with `VITE_` reach the browser, so never give a
secret that prefix. Set these values before starting Vite.

```dotenv
VITE_COMPANY_LAT=<latitude in decimal degrees>
VITE_COMPANY_LNG=<longitude in decimal degrees>
VITE_COMPANY_GPS_ACCURACY=50
```

An admin sets the office radius, the allowed missing minutes and the punch
window at `/admin/settings`. The database stores them in `attendance_settings`.
Changes do not regrade earlier punches, and allowed missing minutes apply to
work days created afterwards.

The frontend checks GPS accuracy for all work modes and the company radius
for office work only. Accuracy must be positive and strictly below
`VITE_COMPANY_GPS_ACCURACY` in metres. Rebuild the frontend when these values
change. The backend stores submitted coordinates and does not read the
frontend environment or verify the device's location.

Attendance starts only after the user agrees to the use of location and photos.
Agreements are stored in `user_consents` and `POST /api/v1/attendance/me` returns
`LOCATION_PHOTO_CONSENT_REQUIRED` without an active one. When the text in
`frontend/src/locales/*/consent.json` changes, raise the version in both
`ConsentPurpose` and `frontend/src/features/consent/api/consents.ts`.

Use HTTPS or localhost and grant location access. The browser requests GPS
once per second while visible, with one request in flight. Address lookup sends
coordinates rounded to four decimals to Nominatim. Set `VITE_NOMINATIM_URL`
to a hosted or self-managed reverse endpoint for multi-user deployments.
Review the [public service policy](https://operations.osmfoundation.org/policies/nominatim/).

## First deployment

Git ignores the migrations and `application.yaml`. Copy
`backend/src/main/resources/db/migration/` and
`backend/src/main/resources/application.yaml` to the server before building there,
or build the jar locally and copy it. The jar contains both, so keep it private.

Start the backend once so it creates the tables, attendance settings and form
types. Then create the first position, office project, shift and admin from the
repository root. The script asks for each value:

```shell
docker compose cp backend/scripts/initial-data.sql postgres:/tmp/initial-data.sql
docker compose exec postgres sh -c 'psql -U $POSTGRES_USER -d $POSTGRES_DB -f /tmp/initial-data.sql'
```

The script saves everything or nothing and stops if the database already has an
account.

The admin has no password. Open the login page and choose "Quên mật khẩu?" to set
one, which needs working email settings. Then:

1. The admin adds the other positions at `/admin/positions`.
2. Level 2 managers sign up and the admin approves them.
3. A level 2 manager creates projects with shifts and a workflow for each form.
   Employees cannot send a form without a workflow.

Nobody can edit the first project in the application because no manager created
it, so check its name, address and shift before pressing Enter on the last value.

## Admin area

Users with the `ADMIN` role go straight to `/admin` after login. They manage
accounts, positions, attendance settings, stored photos, month deletion and the
audit log. They do not approve requests or edit working hours.

If the database already has accounts but no admin, sign up normally, then run
this in the database with the email of that account:

```sql
UPDATE users
SET role = 'ADMIN',
    is_active = true,
    locked_at = NULL,
    manager_id = NULL,
    default_work_mode = 'OFFICE',
    position_id = (SELECT id FROM positions WHERE level = 2 ORDER BY name LIMIT 1)
WHERE email = '<email in lowercase>';
```

Admins review signups without a manager, including every level 2 signup. The
chosen manager reviews the others. Locking an account revokes its refresh
tokens, but an open session can last until its access token expires, up to one
hour.

Deleting a month removes its attendance, requests and files for everyone and
cannot be undone. The database is cleared in one transaction and files are
deleted afterwards. Failed files stay in `stored_file_deletions` and can be
retried at `/admin/deletion`.

`audit_logs` accepts inserts only. A trigger rejects updates and deletions.

## Secrets

Set `JWT_SECRET` (at least 32 characters), `B2_ENDPOINT`, `B2_REGION`,
`B2_BUCKET`, `B2_KEY_ID` and `B2_APPLICATION_KEY` in the root `.env` and
reference them from `application.yaml`:

```yaml
b2:
  endpoint: ${B2_ENDPOINT}
  region: ${B2_REGION}
  bucket: ${B2_BUCKET}
  key-id: ${B2_KEY_ID}
  application-key: ${B2_APPLICATION_KEY}
app:
  security:
    jwt:
      secret: ${JWT_SECRET}
```

## Password reset

Users request a six-digit code by email at `/forgot-password`. The code is valid
for 5 minutes and 5 attempts. Redis stores its hash and limits requests to one
per minute and five per hour for each email, and 30 per hour for each IP
address. Behind a reverse proxy all users share the proxy's address, so forward
the client address before relying on the IP limit.

Set `REDIS_PASSWORD`, `EMAIL_USERNAME` and `EMAIL_PASSWORD` in `.env`. Gmail
needs an app password. Git ignores
`backend/src/main/resources/application.yaml`, so add this to it:

```yaml
spring:
  data:
    redis:
      host: localhost
      port: 6379
      password: ${REDIS_PASSWORD}
      connect-timeout: 500ms
      timeout: 500ms
  mail:
    host: smtp.gmail.com
    port: 587
    username: ${EMAIL_USERNAME}
    password: ${EMAIL_PASSWORD}
    properties:
      mail:
        smtp:
          auth: true
          starttls:
            enable: true
            required: true
          connectiontimeout: 5000
          timeout: 5000
          writetimeout: 5000
```

## Cache

Redis keeps four lists that rarely change for up to one hour: forms, projects
with their shifts, signup options and attendance settings. Saving a change
through the application clears the matching list after the commit. Empty project
and position lists are not kept, so the first deployment needs no clearing. After editing
these tables directly in the database, wait an hour or delete the key, such as
`forms::all`. Without Redis the application reads PostgreSQL. The Redis settings
above are enough. `backend/build.gradle` turns the cache off for tests.

## Tests

The Spring tests need PostgreSQL and Redis. From the repository root run `node --test frontend/tests/*.test.mjs` with Node 26
and `backend\gradlew.bat -p backend test` for the Spring test suite.
