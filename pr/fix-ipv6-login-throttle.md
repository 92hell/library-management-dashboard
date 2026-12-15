## What

The login limiter counted failures per exact address. An IPv6 visitor usually controls a whole /64 (2^64 addresses), so rotating the last 64 bits reset both the per-(username, address) and the per-address counters, and the limits never applied.

`LoginAttemptLimiter` now counts IPv6 addresses by their **/64** (any spelling of the same network gives the same key, zone IDs ignored). IPv4 and IPv4-mapped IPv6 addresses are counted as before; anything that is not an address literal is kept as it is. Only characters valid in an address literal are parsed, so parsing never triggers a DNS lookup. Refused sign-ups use the same limiter, so they are grouped by /64 too.

As agreed, **no per-account limit** was added (proposal 2 in the proposals PR). The hourly sign-up cap and the reset-request cap still count exact IPv6 addresses; that is noted in the proposals as a small follow-up.

## Tests (red → green), in `LoginAttemptLimiterTest`

Before (with `groupOf` as a no-op, i.e. the old behaviour):
```
ipv6PerSlash64:       Expecting value to be true but was false   (20 failures across one /64 did not lock it)
ipv4AndOddAddresses:  expected: "203.0.113.5" but was: "::ffff:203.0.113.5"
```
After: 5/5, plus `LoginThrottlingTest`, `LoginFlowTest`, `ClientAddressesTest`, `BehindProxyTest`.

## Full suite on this branch
Run in a Linux container on this branch (Java 21 locally; CI uses 17):

- `mvn -B clean verify` (H2): 293 tests, 0 failures, 0 errors
- `mvn -B -Pmariadb clean verify` (MariaDB 11.4, Testcontainers): 293 tests, 0 failures, 0 errors
- frontend: `npm ci`, `npm audit --omit=dev --audit-level=high` (0 vulnerabilities), `npm run lint` (clean), `npm test` (177 passed (177)), `npm run build` (ok)
- wake page: `node --test wake/*.test.mjs`: 6 passed
- e2e: `mvn -Pfullstack package` + `npx playwright test`: 18 passed (53.8s)


---
🤖 Generated with [Claude Code](https://claude.com/claude-code)

https://claude.ai/code/session_0165NrQUkcGaMdGG6mGjxuip
