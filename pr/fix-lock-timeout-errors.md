## What

Every change to a loan, copy or fee takes a row lock first. When a lock was held longer than the database waits (lock wait timeout, deadlock), the exception had no handler and the reader got an unexplained **500**.

`ApiExceptionHandler` now maps:
- Spring's `PessimisticLockingFailureException` (includes `CannotAcquireLockException` and deadlocks), and
- JPA's `PessimisticLockException` / `LockTimeoutException` (thrown by direct `EntityManager` calls such as `entityManager.refresh(..)` in services, which Spring does not translate)

to **503 with `Retry-After: 2`** and *"Someone else is changing the same record. Please try again in a moment."*, with the Indonesian text added to `messages_id.json` (*"Data yang sama sedang diubah orang lain. Silakan coba lagi sebentar lagi."*). I chose 503 over 409 because nothing conflicts with the request itself: the same request normally succeeds a moment later.

## Tests (red → green)

New `LockFailureAnswerTest` (all four exception types in English, two in Bahasa Indonesia); `ServerMessagesTest` checks the new message has its translation.

Before: all 6 cases failed with `Servlet Request processing failed: ...LockTimeoutException` / `PessimisticLockException` / `CannotAcquireLockException` / `PessimisticLockingFailureException` (unhandled). After: 6/6, `ServerMessagesTest` 5/5.

## Full suite on this branch
Run in a Linux container on this branch (Java 21 locally; CI uses 17):

- `mvn -B clean verify` (H2): 297 tests, 0 failures, 0 errors
- `mvn -B -Pmariadb clean verify` (MariaDB 11.4, Testcontainers): 297 tests, 0 failures, 0 errors
- frontend: `npm ci`, `npm audit --omit=dev --audit-level=high` (0 vulnerabilities), `npm run lint` (clean), `npm test` (177 passed (177)), `npm run build` (ok)
- wake page: `node --test wake/*.test.mjs`: 6 passed
- e2e: `mvn -Pfullstack package` + `npx playwright test`: 18 passed (53.2s)


---
🤖 Generated with [Claude Code](https://claude.com/claude-code)

https://claude.ai/code/session_0165NrQUkcGaMdGG6mGjxuip
