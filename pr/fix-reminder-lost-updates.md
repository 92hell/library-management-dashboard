**Stacked on the `fix/card-reminder-transaction` PR** (the card-reminder transaction fix): both change `MemberCardReminderJob` and `JobsAndRacesTest`. The diff against that branch is this change only; merge that one first, then retarget this to `main`.

## What

The loan and card reminder jobs read loans/members without the book's or member's lock and then saved the **whole entity** (no `@Version`, no `@DynamicUpdate`). A desk action committed while a run was sending its notices was overwritten when the run committed:

- a **return** went back to `ACTIVE` with no return date;
- a **loan renewal** got its old due date and renewal count back;
- a **card renewal** got its old expiry date back.

Each notice is now recorded with a targeted `UPDATE` that only matches while the row is still what the notice is about (loan `ACTIVE` with the same due date and not yet reminded; card still expiring on that date), and the notice is sent only when that update matched. The run never writes any other column. I chose the guarded update over `lockLoan` per loan because it also avoids reminding about a due date that was just changed by a renewal, and takes no book locks during the nightly run.

## Tests (red → green, on H2 and MariaDB)

Three tests in `JobsAndRacesTest` pause a run while it is sending its first notice (after it has read the rows, via a Mockito spy on `NotificationService`) and make the desk change in another transaction.

Before the fix, **H2** and **MariaDB 11.4 (Testcontainers)** both:
```
JobsAndRacesTest.returnDuringReminders       expected: RETURNED       but was: ACTIVE
JobsAndRacesTest.renewalDuringReminders      due date 2026-12-16 expected to be after 2026-12-16 (reverted)
JobsAndRacesTest.cardRenewalDuringReminders  expected: 2027-12-25     but was: 2026-12-25
Tests run: 8, Failures: 3
```
After: 8/8 on H2 and 8/8 on MariaDB.

Note for review: a first version of the test did not reproduce the loan race, because the job's second query (`findOverdueNotYetNotified`) auto-flushes the dirty loans, so the row lock was already held. The real window is between reading the loans and that flush (while notices are sent), which is where the test now pauses.

## Full suite on this branch
Run in a Linux container on this branch (Java 21 locally; CI uses 17):

- `mvn -B clean verify` (H2): 295 tests, 0 failures, 0 errors
- `mvn -B -Pmariadb clean verify` (MariaDB 11.4, Testcontainers): 295 tests, 0 failures, 0 errors
- frontend: `npm ci`, `npm audit --omit=dev --audit-level=high` (0 vulnerabilities), `npm run lint` (clean), `npm test` (177 passed (177)), `npm run build` (ok)
- wake page: `node --test wake/*.test.mjs`: 6 passed
- e2e: `mvn -Pfullstack package` + `npx playwright test`: 18 passed (58.1s)


---
🤖 Generated with [Claude Code](https://claude.com/claude-code)

https://claude.ai/code/session_0165NrQUkcGaMdGG6mGjxuip
