## What

- **`docker-image` CI job.** Render builds the Dockerfile, but CI never did, so a change that broke the image (a stage, a path, the runtime user) was found only by a failed deploy. The job builds the image, starts it with the demo's settings from `render.yaml` (`h2` profile, demo mode, a CI-only librarian password), waits up to 3 minutes for `/actuator/health` to say UP and for `/` to serve the app, and prints the container log either way.
- **`.github/dependabot.yml`.** Weekly updates for Maven, the frontend and e2e npm packages, and GitHub Actions. Minor and patch updates are grouped into one PR per ecosystem; majors come one by one.

## How it was checked

- Both YAML files parse.
- I could **not** run the full `docker build` in my sandbox: Maven inside the build container fails on my environment's HTTPS proxy certificate (`PKIX path building failed`). That is a sandbox limit, not a problem on GitHub's runners, but it means **this job's first real run is in this PR's CI**.
- I did run the job's start-and-health-check step locally against an image built from the Dockerfile's exact runtime stage, around a jar packaged by `mvn -Pfullstack package`: `Started LibraryApplication in 9.2 s`, health UP and the page served after about 15 s (the step retries through the connection resets while it starts).

## Full suite on this branch
Run in a Linux container on this branch (Java 21 locally; CI uses 17):

- `mvn -B clean verify` (H2): 291 tests, 0 failures, 0 errors
- `mvn -B -Pmariadb clean verify` (MariaDB 11.4, Testcontainers): 291 tests, 0 failures, 0 errors
- frontend: `npm ci`, `npm audit --omit=dev --audit-level=high` (0 vulnerabilities), `npm run lint` (clean), `npm test` (177 passed (177)), `npm run build` (ok)
- wake page: `node --test wake/*.test.mjs`: 6 passed
- e2e: `mvn -Pfullstack package` + `npx playwright test`: 18 passed (52.1s)


---
🤖 Generated with [Claude Code](https://claude.com/claude-code)

https://claude.ai/code/session_0165NrQUkcGaMdGG6mGjxuip
