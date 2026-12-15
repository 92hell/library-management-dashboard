## What

`docs/proposals-2026-12.md`: the audit items that need **your decision** rather than a fix. **Nothing is implemented.** Each item gives what happens today, options, a recommendation and a rough size.

- **Policies:** a current-password check before the email changes; a per-account login slowdown (a growing delay, never a hard lock).
- **Product and scale:** paged My loans history; the Spring Boot 4 / React 19 / OpenPDF 3 upgrades (one at a time; reactstrap is the React 19 blocker).
- **Feature ideas:** one-click renew from the due-soon email, email verification at sign-up, notification preferences, phone-camera barcode scanning at the desk, emails and SMS in the member's language.
- **Found along the way:** the sign-up/reset caps still count exact IPv6 addresses; one flaky e2e journey with a likely (unproven) cause.

Docs only; the full suite was run anyway (below).

## Full suite on this branch
Run in a Linux container on this branch (Java 21 locally; CI uses 17):

- `mvn -B clean verify` (H2): 291 tests, 0 failures, 0 errors
- `mvn -B -Pmariadb clean verify` (MariaDB 11.4, Testcontainers): 291 tests, 0 failures, 0 errors
- frontend: `npm ci`, `npm audit --omit=dev --audit-level=high` (0 vulnerabilities), `npm run lint` (clean), `npm test` (177 passed (177)), `npm run build` (ok)
- wake page: `node --test wake/*.test.mjs`: 6 passed
- e2e: `mvn -Pfullstack package` + `npx playwright test`: 18 passed (55.6s)


---
🤖 Generated with [Claude Code](https://claude.com/claude-code)

https://claude.ai/code/session_0165NrQUkcGaMdGG6mGjxuip
