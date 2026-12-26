# User Registration UI

A React single-page application for registering and signing in users. The registration form collects personal and contact details, country and state, preferred languages, gender, and password information. The app loads reference data from the backend, guides new users through email activation, and opens an authenticated workspace after login with profile, password, and administration tools.

## Requirements

- Node.js and npm
- The user-registration backend, available at `http://localhost:8080` by default

## Getting started

From this directory, install dependencies and start the Vite development server:

```bash
npm install
npm run dev
```

Open the local URL printed by Vite. The backend must be running for reference data and registration requests to work.

Newly registered accounts receive an 8-digit one-time verification code by email. Open the UI and choose `Verify email` to enter the email address and code; no activation link is sent or opened. Codes expire after 10 minutes by default and are disabled after five incorrect attempts. Set backend variable `APP_VERIFICATION_CODE_TTL` to change the code lifetime. After verification, sign in with the generated username shown on the registration success page and the password chosen during registration. Successful login creates an `HttpOnly` server session; the workspace restores that session after refresh and signs out after 20 minutes without activity. A warning appears during the final minute, and confirmed activity resets the idle timeout.

## Roles and workspace access

New registrations receive the `USER` role; the registration request cannot choose or change a role. To sign in as the first/super administrator without registering, set both backend-only variables `APP_SUPER_ADMIN_USERNAME` and `APP_SUPER_ADMIN_PASSWORD` in the backend environment or optional ignored root `.env` file, then start the backend. The configured password is BCrypt-hashed in memory at startup; keep the actual `.env` private and never place credentials in `user-ui/.env` or commit them. Existing registered accounts can still receive `ADMIN` through the database role or the `APP_ADMIN_USERNAMES` bootstrap list, and administrators can promote registered users from the User Directory; role changes take effect at the promoted user's next login.

Only `ADMIN` accounts can open the User Directory or call the protected user list, detail, role-assignment, update, delete, and account-activation endpoints. The directory supports searching and filtering accounts, viewing details, editing profile fields, promoting users to `ADMIN`, and deleting accounts after confirmation. It displays account status and offers confirmed activation only for `CREATED` accounts. Administrators cannot delete the account they are currently using; role demotion is not exposed. Account Settings loads the current user's profile, allows editing only username, email, and phone, and refreshes the session identity after saving. Signed-in users can change their password there. The Login page links to a public password-reset code request and confirmation flow. Regular users can also review session expiry and manually refresh their session. The profile-avatar menu provides Account Settings and Sign out. The navbar displays `Admin Portal` for administrators and `User Portal` for regular users or visitors.

Login returns an HS256-signed JWT containing the username, role, and server-session binding. The UI keeps it in memory and sends it as a bearer `Authorization` header; the backend verifies the signature, expiration, session, and role. The existing `HttpOnly` session cookie still enforces the 20-minute idle timeout and CSRF protection. Set `APP_JWT_SECRET` to a secret of at least 32 UTF-8 bytes for a stable key; do not commit it or put it in a `VITE_*` setting. If omitted, the backend generates a temporary random key, which is suitable for local development but invalidates tokens when that backend process restarts. `APP_JWT_ACCESS_TOKEN_TTL` changes the default 20-minute access-token lifetime.

For a faster local timeout check, set the backend environment variable before starting it. In PowerShell, use:

```powershell
$env:APP_SESSION_IDLE_TIMEOUT = '2m'
```

The UI warning still appears during the final minute. Restarting the backend resets its in-memory H2 database, so register and verify a test account again after a restart. The default local cookie works over HTTP; set `SESSION_COOKIE_SECURE=true` when running the backend over HTTPS.

## Configuration

The API base URL defaults to `http://localhost:8080/api/v1`. To use another base URL, set `VITE_API_BASE_URL` in a `.env` file in this directory, for example:

```env
VITE_API_BASE_URL=http://localhost:8080/api/v1
```

The endpoint paths can also be overridden with Vite environment variables:

| Variable | Default path |
| --- | --- |
| `VITE_USERS_ENDPOINT` | `/users` |
| `VITE_LOGIN_ENDPOINT` | `/auth/login` |
| `VITE_SESSION_ENDPOINT` | `/auth/session` |
| `VITE_SESSION_ACTIVITY_ENDPOINT` | `/auth/activity` |
| `VITE_LOGOUT_ENDPOINT` | `/auth/logout` |
| `VITE_USER_BY_ID_ENDPOINT` | `/users/{id}` |
| `VITE_USER_ROLE_ENDPOINT` | `/users/{id}/role` |
| `VITE_VERIFY_EMAIL_ENDPOINT` | `/users/verify-email` |
| `VITE_COUNTRIES_ENDPOINT` | `/countries` |
| `VITE_STATES_ENDPOINT` | `/states` |
| `VITE_LANGUAGES_ENDPOINT` | `/languages` |
| `VITE_PROFILE_ENDPOINT` | `/users/me` |
| `VITE_PASSWORD_CHANGE_ENDPOINT` | `/auth/password/change` |
| `VITE_PASSWORD_RESET_REQUEST_ENDPOINT` | `/auth/password-reset/request` |
| `VITE_PASSWORD_RESET_CONFIRM_ENDPOINT` | `/auth/password-reset/confirm` |
| `VITE_USER_ADMIN_ACTIVATE_ENDPOINT` | `/users/{id}/admin-activate` |

Vite exposes these settings to the client, so do not put secrets in them.

## Available scripts

- `npm run dev` — start the development server.
- `npm run build` — create a production build in `dist/`.
- `npm run preview` — serve the production build locally.
- `npm run lint` — run ESLint.

## Tech stack

React, Vite, and Redux Toolkit with React Redux.
