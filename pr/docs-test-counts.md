## What

- **Generator miscount.** `scripts/generate-test-catalog.py` matched `it('` anywhere, so two `split('?')` calls in test bodies (`CatalogueFilters.test.jsx`, `LibrarianPages.test.jsx`) were listed and counted as tests: it reported **179** frontend tests where Vitest runs **177**. The pattern now needs a word boundary (`\b(describe|it)\(`).
- **README totals.** The README's "Tested:" line was typed by hand and had drifted (272 / 179 / 16). The generator now writes it from the same counts as `docs/TESTING.md` (**275** backend test methods, **177** frontend, **18** end-to-end) and fails loudly if that sentence is reworded. Backend surefire runs 291 (parameterised tests count once per case); the README keeps counting methods, as before.

Several other open PRs add tests and regenerated `docs/TESTING.md` with the old pattern (so their frontend totals read 2 too high). Whichever merges after this one: re-run `python3 scripts/generate-test-catalog.py` to fix both files; conflicts in `docs/TESTING.md` can always be resolved by regenerating.

## Check

`python3 scripts/generate-test-catalog.py` → `275 backend, 177 frontend, 18 e2e, 6 wake`; Vitest: `Tests 177 passed (177)`.

## Full suite on this branch
Run in a Linux container on this branch (Java 21 locally; CI uses 17):

- `mvn -B clean verify` (H2): 291 tests, 0 failures, 0 errors
- `mvn -B -Pmariadb clean verify` (MariaDB 11.4, Testcontainers): 291 tests, 0 failures, 0 errors
- frontend: `npm ci`, `npm audit --omit=dev --audit-level=high` (0 vulnerabilities), `npm run lint` (clean), `npm test` (177 passed (177)), `npm run build` (ok)
- wake page: `node --test wake/*.test.mjs`: 6 passed
- e2e: `mvn -Pfullstack package` + `npx playwright test`: 18 passed (52.2s)


---
🤖 Generated with [Claude Code](https://claude.com/claude-code)

https://claude.ai/code/session_0165NrQUkcGaMdGG6mGjxuip
