## What

The navbar polled `/api/notifications/unread-count` every minute for as long as a tab stayed open, hidden or not. That kept the 30-minute session alive in a forgotten tab and kept the free Render demo from ever going to sleep.

Polling now runs only while the page is visible (`document.visibilityState`); when the tab is shown again the count is refreshed at once and polling resumes. A tab opened in the background waits until it is shown.

## Test (red → green)

New `frontend/src/notifications.test.jsx` (fake timers, mocked visibility):

Before the fix:
```
× is not polled while the tab is hidden ...     expected 61 to be 1
× is refreshed at once when the tab is shown again, then every minute   expected 11 to be 2
× opened in a background tab, waits until the tab is shown   expected 1 to be +0
Tests  3 failed | 1 passed (4)
```
After: 4/4.

## Full suite on this branch
Run in a Linux container on this branch (Java 21 locally; CI uses 17):

- `mvn -B clean verify` (H2): 291 tests, 0 failures, 0 errors
- `mvn -B -Pmariadb clean verify` (MariaDB 11.4, Testcontainers): 291 tests, 0 failures, 0 errors
- frontend: `npm ci`, `npm audit --omit=dev --audit-level=high` (0 vulnerabilities), `npm run lint` (clean), `npm test` (181 passed (181)), `npm run build` (ok)
- wake page: `node --test wake/*.test.mjs`: 6 passed
- e2e: `mvn -Pfullstack package` + `npx playwright test`: 18 passed (1.0m)


---
🤖 Generated with [Claude Code](https://claude.com/claude-code)

https://claude.ai/code/session_0165NrQUkcGaMdGG6mGjxuip
