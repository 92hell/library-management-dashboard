## What

- zxing `core` 3.5.3 → **3.5.4** (card barcodes)
- bootstrap 5.3.8 → **5.3.9**, vite 8.3.5 → **8.4.3**, eslint 10.14.0 → **10.17.0** (vite and eslint are minor bumps within their major, as listed in the audit)
- **minimatch override removed**: eslint 10.17 and `@eslint/config-array` depend on minimatch 11 themselves (now 11.0.13). The override's lock entry (11.0.4) was the one *high* advisory in the full `npm audit`. The ROADMAP item for it is removed.
- **cross-spawn 7.0.6 → 7.1.2** in the lockfile only (eslint allows `^7.0.6`): the remaining *critical* advisory (dev dependency, Windows only).

No major updates (Spring Boot 4, React 19, OpenPDF 3); see the proposals PR.

## Audit

| | `main` | this branch |
|---|---|---|
| `npm audit --omit=dev` (what CI checks) | 0 | 0 |
| `npm audit` (all dependencies) | 2 (1 high minimatch, 1 critical cross-spawn) | **0** |

No red→green: this is a dependency update. The card barcode test (`CardRemindersAndPrintTest`, which decodes the printed Code 128) and the rest of the suite cover zxing.

## Full suite on this branch
Run in a Linux container on this branch (Java 21 locally; CI uses 17):

- `mvn -B clean verify` (H2): 291 tests, 0 failures, 0 errors
- `mvn -B -Pmariadb clean verify` (MariaDB 11.4, Testcontainers): 291 tests, 0 failures, 0 errors
- frontend: `npm ci`, `npm audit --omit=dev --audit-level=high` (0 vulnerabilities), `npm run lint` (clean), `npm test` (177 passed (177)), `npm run build` (ok)
- wake page: `node --test wake/*.test.mjs`: 6 passed
- e2e: `mvn -Pfullstack package` + `npx playwright test`: 18 passed (54.9s)


---
🤖 Generated with [Claude Code](https://claude.com/claude-code)

https://claude.ai/code/session_0165NrQUkcGaMdGG6mGjxuip
