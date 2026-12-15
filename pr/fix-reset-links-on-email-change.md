## What

A password-reset link emailed before an email change kept working for its full 30 minutes after the change, so whoever controlled the old address could still take over the account.

- **Profile** (`AccountService.updateProfile`): changing the account email deletes the account's pending reset links (audited as `EMAIL_CHANGED`). Saving with the same address, in any letter case, keeps them.
- **Desk** (`MemberService.update`): a customer's reset links go to the email **on their library card**, which librarians can change at the desk. That path had the same gap, so changing the card's email also deletes the linked account's pending links (audited with the librarian's name). This goes slightly beyond the audit item, which named only the profile path.

As agreed, no current-password prompt was added; that is proposal 1 in the proposals PR.

## Tests (red → green), in `PasswordResetTest`

Before the fix:
```
PasswordResetTest.emailChangeCancelsLinks:130      Status expected:<400> but was:<204>
PasswordResetTest.deskEmailChangeCancelsLinks:147  Status expected:<400> but was:<204>
```
(204 = the old link still reset the password.) `sameEmailKeepsLink` passes before and after; it guards against cancelling links for no reason.

After: `PasswordResetTest` 11/11, plus `ProfileTest`, `MemberApiTest`, `MemberCardsTest`, `MemberMergeTest`.

## Full suite on this branch
Run in a Linux container on this branch (Java 21 locally; CI uses 17):

- `mvn -B clean verify` (H2): 294 tests, 0 failures, 0 errors
- `mvn -B -Pmariadb clean verify` (MariaDB 11.4, Testcontainers): 294 tests, 0 failures, 0 errors
- frontend: `npm ci`, `npm audit --omit=dev --audit-level=high` (0 vulnerabilities), `npm run lint` (clean), `npm test` (177 passed (177)), `npm run build` (ok)
- wake page: `node --test wake/*.test.mjs`: 6 passed
- e2e: `mvn -Pfullstack package` + `npx playwright test`: 18 passed (52.0s)


---
🤖 Generated with [Claude Code](https://claude.com/claude-code)

https://claude.ai/code/session_0165NrQUkcGaMdGG6mGjxuip
