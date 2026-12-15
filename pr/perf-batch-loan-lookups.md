## What

Every loan in a list ran its own queries: its book's queue (queue position), whether anyone waits for its book (can it be renewed), and its fine. Every fine in a list ran its own payments query.

`LoanViews.ofAll` and `FineService` now look these up **once per list** (`IN` queries: `findQueues`, `booksSomeoneIsWaitingFor`, `findAllByLoanIdIn`, `findAllByFineIdInOrderByIdAsc`) and assemble the same responses. Single-loan answers go through the same code. **Response shapes are unchanged; no paging was added.** The librarian's loan list (`/api/borrowed-books`) and the fines desk were also per-row (via `Page.map`), so they are batched too.

## Test (red → green)

New `ListQueryCountTest` counts SQL statements (Hibernate statistics, cold persistence context) for 2 rows of each kind, then for 6:

| Endpoint | Before (2 → 6 rows) | After (2 → 6 rows) |
|---|---|---|
| `/api/borrowed-books` | 12 → 32 | 5 → 5 |
| `/api/my/loans` | 8 → 20 | 5 → 5 |
| `/api/fines` | 4 → 8 | 3 → 3 |
| `/api/my/fines` | 5 → 9 | 4 → 4 |

`sameAnswers` (queue positions, can-renew, fees, payments) passes before and after.

## Full suite on this branch
Run in a Linux container on this branch (Java 21 locally; CI uses 17):

- `mvn -B clean verify` (H2): 296 tests, 0 failures, 0 errors
- `mvn -B -Pmariadb clean verify` (MariaDB 11.4, Testcontainers): 296 tests, 0 failures, 0 errors
- frontend: `npm ci`, `npm audit --omit=dev --audit-level=high` (0 vulnerabilities), `npm run lint` (clean), `npm test` (177 passed (177)), `npm run build` (ok)
- wake page: `node --test wake/*.test.mjs`: 6 passed
- e2e: `mvn -Pfullstack package` + `npx playwright test`: 18 passed (53.0s)


---
🤖 Generated with [Claude Code](https://claude.com/claude-code)

https://claude.ai/code/session_0165NrQUkcGaMdGG6mGjxuip
