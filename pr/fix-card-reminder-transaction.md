## What

The nightly card-expiry reminder sent the same reminder every day. `MemberCardReminderJob.run()` called `remind()` on itself, which bypasses Spring's transactional proxy: members were loaded outside a transaction and the "reminded for this expiry date" mark (`cardReminderSentFor`) was never saved.

`run()` now opens an explicit transaction with `TransactionTemplate`, as `LoanReminderJob` already does.

## Test (red → green)

New test in `JobsAndRacesTest` (no test transaction, as the scheduler runs it): run the job twice; the mark is saved and exactly one CARD_EXPIRING notification exists. The existing tests missed this because they call `remind()` inside a test transaction.

Before the fix:
```
JobsAndRacesTest.scheduledCardReminder <<< FAILURE!
expected: 2026-12-25 (java.time.LocalDate)
 but was: null
```
After: `JobsAndRacesTest` 6/6, `CardRemindersAndPrintTest` 7/7.

## Full suite on this branch
Run in a Linux container on this branch (Java 21 locally; CI uses 17):

- `mvn -B clean verify` (H2): 292 tests, 0 failures, 0 errors
- `mvn -B -Pmariadb clean verify` (MariaDB 11.4, Testcontainers): 292 tests, 0 failures, 0 errors
- frontend: `npm ci`, `npm audit --omit=dev --audit-level=high` (0 vulnerabilities), `npm run lint` (clean), `npm test` (177 passed (177)), `npm run build` (ok)
- wake page: `node --test wake/*.test.mjs`: 6 passed
- e2e: `mvn -Pfullstack package` + `npx playwright test`: 1 flaky 17 passed (1.1m). The flaky one is `borrowing.spec.js:17` (*Ready for pickup* not found, passed on retry); it failed the same way on unchanged `main` in the baseline run, see the proposals PR.


---
🤖 Generated with [Claude Code](https://claude.com/claude-code)

https://claude.ai/code/session_0165NrQUkcGaMdGG6mGjxuip
