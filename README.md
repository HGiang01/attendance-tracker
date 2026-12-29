# attendance-tracker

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

Set these values in `frontend/.env` before starting Vite.

```dotenv
VITE_COMPANY_LAT=<latitude in decimal degrees>
VITE_COMPANY_LNG=<longitude in decimal degrees>
VITE_COMPANY_BUFFER=<positive radius in metres>
VITE_COMPANY_GPS_ACCURACY=50
```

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

## Tests

The Spring tests need PostgreSQL and Redis. From the repository root run `node --test frontend/tests/*.test.mjs` with Node 26
and `backend\gradlew.bat -p backend test` for the Spring test suite.
