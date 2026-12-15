import { defineConfig, devices } from '@playwright/test';

// The app under test: the jar built by `mvn -Pfullstack package`, on an in-memory H2 database
// (fresh every run) with a known first-librarian password. Reminder jobs are off. Email goes to a
// fake SMTP server started next to it, so password reset by email can be tested.
const port = process.env.E2E_PORT ?? '8099';
// The fake mail server (fake-smtp.mjs): the app sends email to it, tests read it over HTTP.
const smtpPort = process.env.E2E_SMTP_PORT ?? '2525';
export const MAILBOX_URL = `http://localhost:${process.env.E2E_MAILBOX_PORT ?? '8098'}`;
export const LIBRARIAN = { username: 'librarian', password: 'e2e-librarian-password' };

export default defineConfig({
  testDir: './tests',
  // One app instance; tests create their own uniquely named data, so they never share state.
  workers: 1,
  retries: process.env.CI ? 1 : 0,
  reporter: process.env.CI ? [['list'], ['html', { open: 'never' }]] : 'list',
  use: {
    baseURL: `http://localhost:${port}`,
    trace: 'retain-on-failure',
    screenshot: 'only-on-failure',
  },
  projects: [
    {
      name: 'chromium',
      testIgnore: /mobile\.spec\.js/,
      use: {
        ...devices['Desktop Chrome'],
        // Lets a machine with a preinstalled Chromium skip `playwright install`.
        ...(process.env.PW_CHROMIUM_PATH ? { launchOptions: { executablePath: process.env.PW_CHROMIUM_PATH } } : {}),
      },
    },
    {
      // Phone-sized checks (mobile.spec.js). Pixel 7 runs on Chromium, the browser CI installs.
      name: 'phone',
      testMatch: /mobile\.spec\.js/,
      use: {
        ...devices['Pixel 7'],
        ...(process.env.PW_CHROMIUM_PATH ? { launchOptions: { executablePath: process.env.PW_CHROMIUM_PATH } } : {}),
      },
    },
  ],
  webServer: [{
    command: 'node fake-smtp.mjs',
    url: `${MAILBOX_URL}/health`,
    reuseExistingServer: !process.env.CI,
    env: { E2E_SMTP_PORT: smtpPort, E2E_MAILBOX_PORT: new URL(MAILBOX_URL).port },
  }, {
    command: 'java -jar ../target/library-dashboard-*.jar',
    url: `http://localhost:${port}/actuator/health`,
    timeout: 120_000,
    reuseExistingServer: !process.env.CI,
    stdout: 'ignore',
    stderr: 'pipe',
    env: {
      SERVER_PORT: port,
      SPRING_PROFILES_ACTIVE: 'h2',
      SPRING_DATASOURCE_URL: 'jdbc:h2:mem:e2e;MODE=MariaDB;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1',
      LIBRARIAN_USERNAME: LIBRARIAN.username,
      LIBRARIAN_PASSWORD: LIBRARIAN.password,
      LOAN_REMINDER_CRON: '-',
      ISBN_LOOKUP_URL: '',
      BOOK_COVERS: 'false',
      LOGGING_FILE_PATH: 'logs',
      // The journeys register many customers from this one machine.
      LIBRARY_SECURITY_MAX_SIGNUPS_PER_HOUR: '1000',
      NOTIFY_EMAIL_ENABLED: 'true',
      SPRING_MAIL_HOST: 'localhost',
      SPRING_MAIL_PORT: smtpPort,
      MAIL_SMTP_AUTH: 'false',
      MAIL_STARTTLS: 'false',
      APP_BASE_URL: `http://localhost:${port}`,
    },
  }],
});
