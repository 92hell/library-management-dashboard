## What

An error thrown while rendering any page unmounted the whole React tree and left a blank screen with no way forward.

`Layout` now wraps the page in an `ErrorBoundary`: the menu stays, and the page area shows *"Something went wrong"* with a **Reload page** button, in English or Bahasa Indonesia (*"Terjadi kesalahan"* / *"Muat ulang halaman"*). The boundary is keyed by the address, so going to another page starts afresh. The error is still logged to the console.

## Test (red → green)

New `ErrorBoundary.test.jsx` renders the real `Layout` with a page that throws.

Before: `× shows a message and a reload button inside the page, and keeps the menu`, `× says the same in Bahasa Indonesia` (the whole tree unmounted). After: 2/2; the i18n test confirms the new texts are translated.

## Full suite on this branch
Run in a Linux container on this branch (Java 21 locally; CI uses 17):

- `mvn -B clean verify` (H2): 291 tests, 0 failures, 0 errors
- `mvn -B -Pmariadb clean verify` (MariaDB 11.4, Testcontainers): 291 tests, 0 failures, 0 errors
- frontend: `npm ci`, `npm audit --omit=dev --audit-level=high` (0 vulnerabilities), `npm run lint` (clean), `npm test` (179 passed (179)), `npm run build` (ok)
- wake page: `node --test wake/*.test.mjs`: 6 passed
- e2e: `mvn -Pfullstack package` + `npx playwright test`: 18 passed (52.2s)


---
🤖 Generated with [Claude Code](https://claude.com/claude-code)

https://claude.ai/code/session_0165NrQUkcGaMdGG6mGjxuip
