# Proposals, December 2026

Decisions for the owner that came out of the December audit. Nothing here is implemented; each item
says what happens today, the options, a recommendation and the rough size of the work. The fixes
that did not need a decision went in as separate pull requests.

## Policy decisions

### 1. Ask for the current password before the email address changes

**Today.** A signed-in customer can change their account email on the profile page without
re-entering their password. The email is where password-reset links go, so anyone who gets hold of
an open session (a shared computer, a stolen phone) can point the account at their own address and
then reset the password, taking the account over for good. (A separate pull request already makes
links sent *before* a change stop working.)

**Options.**
- **A. Current password required to change the email** (the same check as changing the password).
  Simple, and the usual practice.
- **B. Confirm the new address first:** send a link to the new address, switch only once it is
  opened; also notify the old address. Stronger, but needs email set up (it is optional today) and a
  pending-change state.
- **C. Leave as is.**

**Recommendation.** A now (small: one field on the profile form, one check in
`AccountService.updateProfile`, translations, tests); B together with email verification at sign-up
(proposal 6), which needs the same "confirm an address" machinery.

### 2. Slow down guessing against one account from many addresses

**Today.** Login is throttled per (username, address) pair and per address (5 and 20 failures in 15
minutes; IPv6 by /64 after the pending pull request). Someone with many addresses (a botnet,
rotating proxies) can still try a few passwords per address against one account, without limit
overall. Passwords must be 10+ characters, which limits the damage, but nothing stops slow
guessing.

**Options.**
- **A. A per-account delay**, growing with recent failures from any address (e.g. 1 s after 10,
  up to 30 s), never a hard lock. Slows guessing without letting anyone lock a member out.
- **B. A hard per-account lock** after N failures. Simple, but anyone who knows a username can lock
  that member out: not recommended for a library where usernames are not secret.
- **C. A CAPTCHA** after repeated failures for an account. Effective, but adds a third-party service
  and an accessibility cost.

**Recommendation.** A, applied in `LoginAttemptLimiter` and audited, with a test that one member's
failures never block another member. Small to medium.

## Product and scale

### 3. Paged "My loans" history

**Today.** `/api/my/loans` returns every loan a member ever had, sorted for attention first. That is
fine for years of normal use (a heavy reader has a few hundred rows), and lists are now built with a
fixed number of queries (pending pull request), but the response grows without limit.

**Proposal.** Keep the "needs attention" part (holds, overdue, on loan, requests) unpaged, and page
the history (returned, cancelled, declined) with the same pager the librarian lists use. The API
would need a new shape (`{ current: [...], history: { content, page, ... } }`), so it touches the
frontend and its tests too. Medium. Worth doing before the history gets long, not urgent.

### 4. Major upgrades: Spring Boot 4, React 19, OpenPDF 3

| Upgrade | Now | Why | Cost and risk |
|---|---|---|---|
| Spring Boot 3.5 -> 4.0 | 3.5.16 | 3.5 is the last 3.x line and each line's free support is short (check the end date on spring.io); Boot 4 brings Spring Framework 7 and Jackson 3. | Jackson 3 package changes, Spring Security 7 configuration changes, Hibernate 7. Medium to large; the 275 backend tests on H2 and MariaDB make it safe to try. |
| React 18 -> 19 | 18.3.1 | Current major; needed by newer libraries over time. | reactstrap 9 is not tested on React 19 and is barely maintained; may mean moving to plain Bootstrap markup or another library. Medium to large. |
| OpenPDF 2 -> 3 | 2.0.3 | Current major, fixes. | Package and API changes in the receipt PDF code; the receipt signature covers the receipt text, not the PDF bytes, so signatures are unaffected. Small to medium. |

**Recommendation.** One at a time, each in its own pull request, in this order: OpenPDF (smallest),
Spring Boot 4 (support window), React 19 last, after deciding what replaces reactstrap. Dependabot
(pending pull request) will offer each of these as its own pull request.

## Feature ideas

### 5. One-click renew from the due-soon email

**Today.** The due-soon reminder (in the app, and by email when set up) says when the book is due;
renewing means signing in and opening My loans.

**Proposal.** Add a "Renew" link to the email: a single-use, short-lived signed token (like the
password-reset link) that opens a confirmation page ("Renew *Laskar Pelangi* until 12 January?")
and renews on one click, under the normal rules (not overdue, nobody waiting, renewal limit, card
valid). A plain GET must never renew by itself, as mail scanners open links. Medium.

### 6. Email verification at sign-up

Already on the ROADMAP. A code or link to the email before the account becomes usable; removes the
last difference between "created" and "refused" for someone else's address, and stops the sign-up
form being used to send mail to arbitrary addresses. Shares the machinery of proposal 1B. Medium.

### 7. Notification preferences

Already on the ROADMAP. Members choose channels (in-app always on; email / SMS / WhatsApp) and can
opt out of reminders; quiet hours for SMS/WhatsApp. Stored per account, respected by
`NotificationDispatcher`. Medium.

### 8. Scanning barcodes with a phone camera at the desk

**Today.** The desk lends and returns by barcode using a USB scanner that types into a field. On a
phone or tablet the barcode has to be typed by hand.

**Proposal.** A "Scan with camera" button next to the barcode fields, using the browser's
`BarcodeDetector` where available (Chrome on Android) with a small JavaScript fallback for Code 128
(the format of copy and card barcodes). Camera access needs HTTPS (the demo has it) and a permission
prompt; nothing leaves the device. Small to medium, frontend only.

### 9. Emails and SMS in the member's language

**Today.** The app follows the browser language, but emails, SMS and the history lines on signed
receipts are always in English (README). An Indonesian-speaking member gets English reminders.

**Proposal.** Store a preferred language per account (set from the language switch when signed in,
changeable on the profile), and render outgoing messages with the existing Indonesian texts
(`messages_id.json` already has every notification). Receipts stay bilingual as they are. Small to
medium.

## Found along the way

- **Sign-up and password-reset limits still count IPv6 addresses one by one.** The /64 grouping
  (pending pull request) is in the login limiter, which also covers refused sign-ups; the hourly
  sign-up cap and the reset-request cap (`SignUpLimiter`, `PasswordResetLimiter`) could use the same
  grouping. Small; left out to keep that pull request to what was asked.
- **One end-to-end journey is flaky.** "a customer requests a book, the librarian approves and hands
  it over" failed its first try in 2 of the full runs made for these pull requests (one of them on
  unchanged `main`) with *Ready for pickup* not found, and passed on retry. A likely cause, not yet proven: the test opens the next page right after
  clicking *Approve*, so the page can load before the approval has been saved. Waiting for the
  approval's confirmation before navigating should fix it.
