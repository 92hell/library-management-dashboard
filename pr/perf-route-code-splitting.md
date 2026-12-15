## What

The whole app was one script that every visitor downloaded before seeing the sign-in page. Pages other than sign-in and home are now loaded with `React.lazy` when first opened. Each lazy page has its own `Suspense` with the existing spinner, so the menu stays while a page's file loads. `Layout.jsx` is not changed, to keep this independent of the error-boundary PR.

## Build output

Before (`main`):
```
dist/assets/index-BqJzQc8s.js   392.63 kB │ gzip: 111.76 kB
```
After (largest chunks; 39 JavaScript files in all, every page chunk under 19 kB):
```
dist/assets/hooks-6Ui4Wbyg.js     189.42 kB │ gzip: 61.39 kB   (shared vendor code, preloaded)
dist/assets/index-CU0tubS1.js      98.35 kB │ gzip: 28.39 kB
dist/assets/BookEdit-fWlYrtA-.js   18.58 kB │ gzip:  6.32 kB
dist/assets/ReportsPage-CHUEHvQk.js 10.08 kB │ gzip: 3.65 kB
...
```
**First visit** (`index` + preloaded `hooks` chunk): **287.77 kB / 89.78 kB gzipped**, down from 392.63 / 111.76 (−27% / −20%).

## Tests

No red→green here (it is a size change). One frontend test (`PasswordResetPages.test.jsx`) checked the address in the same tick as the reset page appeared; with the lazy page, the effect that removes the token runs a tick later, so the test now `waitFor`s it. The token is still removed on mount. Vitest 177/177 (run twice), and **e2e stays green** (see below).

## Full suite on this branch
Run in a Linux container on this branch (Java 21 locally; CI uses 17):

- `mvn -B clean verify` (H2): 291 tests, 0 failures, 0 errors
- `mvn -B -Pmariadb clean verify` (MariaDB 11.4, Testcontainers): 291 tests, 0 failures, 0 errors
- frontend: `npm ci`, `npm audit --omit=dev --audit-level=high` (0 vulnerabilities), `npm run lint` (clean), `npm test` (177 passed (177)), `npm run build` (ok)
- wake page: `node --test wake/*.test.mjs`: 6 passed
- e2e: `mvn -Pfullstack package` + `npx playwright test`: 18 passed (52.8s)


---
🤖 Generated with [Claude Code](https://claude.com/claude-code)

https://claude.ai/code/session_0165NrQUkcGaMdGG6mGjxuip
