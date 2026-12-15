## What

The hourly limits checked (`isBlocked`) and counted (`record`) in two separate steps, so requests arriving together all passed the check before any was counted. For sign-ups the gap spanned the whole registration (BCrypt hash, database writes), so **8 simultaneous sign-ups from one address created 8 accounts against a limit of 3**.

- `HourlyCounter.tryAcquire` checks and counts in one synchronized step; `release` gives one back.
- `PasswordResetLimiter` (per address and per account) uses `tryAcquire`.
- Sign-ups reserve a slot before the account is created (`SignUpLimiter.tryReserve`) and give it back in a `finally` when the registration is refused, so refusals still do not use up the address's sign-ups (unchanged behaviour).

(The audit's line numbers for this item did not match the code at `a8a3b10`; the pattern did.)

## Tests (red → green)

- `SignUpRaceTest` (no test transaction, own database): 8 sign-ups from one address released together by a barrier.
- `RateLimitRaceTest`: 16 threads × 300 rounds against the reset limits; the reservation/give-back of sign-ups.

Before the fix:
```
SignUpRaceTest: Expected size: 3 but was: 8 in: [201, 201, 201, 201, 201, 201, 201, 201]
RateLimitRaceTest.passwordResetPerAccount: expected: 3 but was: 5   (3 of 3 runs failed)
RateLimitRaceTest.passwordResetPerAddress: expected: 5 but was: 6   (3 of 3 runs failed)
```
After: all pass (`SignUpRaceTest` 1/1, `RateLimitRaceTest` 3/3), plus the existing registration and reset tests.

## Full suite on this branch
Run in a Linux container on this branch (Java 21 locally; CI uses 17):

- `mvn -B clean verify` (H2): 295 tests, 0 failures, 0 errors
- `mvn -B -Pmariadb clean verify` (MariaDB 11.4, Testcontainers): 295 tests, 0 failures, 0 errors
- frontend: `npm ci`, `npm audit --omit=dev --audit-level=high` (0 vulnerabilities), `npm run lint` (clean), `npm test` (177 passed (177)), `npm run build` (ok)
- wake page: `node --test wake/*.test.mjs`: 6 passed
- e2e: `mvn -Pfullstack package` + `npx playwright test`: 18 passed (55.9s)


---
🤖 Generated with [Claude Code](https://claude.com/claude-code)

https://claude.ai/code/session_0165NrQUkcGaMdGG6mGjxuip
