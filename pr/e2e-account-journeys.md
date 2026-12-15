## What

Three new Playwright journeys (ROADMAP: "more journeys"), in `e2e/tests/accounts.spec.js`:

1. A visitor registers online (from the sign-in page's link), is signed in, and the profile shows a library card.
2. A member with a card from the desk (created by a librarian, with a loan recorded at the desk) links it online with the card ID and the email on file; the profile shows that card and My loans shows the desk loan.
3. **Forgot password:** the link arrives by **email**, sets a new password once, the old password stops working (401 with a valid CSRF token), and the link cannot be reused.

**Fake SMTP server.** `e2e/fake-smtp.mjs` (plain Node, no new dependency) is started by `playwright.config.js` next to the app. It accepts every message (no auth, no TLS), decodes quoted-printable/base64 bodies, and shows them at `GET /messages`; `latestEmailTo()` in `support.js` waits for a message. The e2e app now runs with email notifications on (`MAIL_SMTP_AUTH=false`, `MAIL_STARTTLS=false`) and `APP_BASE_URL` pointing at itself. Ports can be moved with `E2E_SMTP_PORT` / `E2E_MAILBOX_PORT`.

No red→green: these are new journeys over existing behaviour. They passed on the first run; the full e2e run below shows that turning email on in the e2e app does not change the other journeys.

## Full suite on this branch
Run in a Linux container on this branch (Java 21 locally; CI uses 17):

- `mvn -B clean verify` (H2): 291 tests, 0 failures, 0 errors
- `mvn -B -Pmariadb clean verify` (MariaDB 11.4, Testcontainers): 291 tests, 0 failures, 0 errors
- frontend: `npm ci`, `npm audit --omit=dev --audit-level=high` (0 vulnerabilities), `npm run lint` (clean), `npm test` (177 passed (177)), `npm run build` (ok)
- wake page: `node --test wake/*.test.mjs`: 6 passed
- e2e: `mvn -Pfullstack package` + `npx playwright test`: 21 passed (56.9s)


---
🤖 Generated with [Claude Code](https://claude.com/claude-code)

https://claude.ai/code/session_0165NrQUkcGaMdGG6mGjxuip
