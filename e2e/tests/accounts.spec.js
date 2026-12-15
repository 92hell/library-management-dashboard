import { expect, test } from '@playwright/test';
import {
  apiAs, createBook, isoDaysFromToday, LIBRARIAN, latestEmailTo, PASSWORD, registerCustomer, signIn, unique,
} from './support.js';

/** Fills in the sign-up form's personal details and account. */
async function fillRegistration(page, { name, email, phone, username }) {
  await page.getByLabel('Full name').fill(name);
  await page.getByLabel('Email').fill(email);
  await page.getByLabel('Phone').fill(phone);
  await page.getByLabel('Date of birth').fill('1995-03-04');
  await page.getByLabel('Username').fill(username);
  await page.getByLabel('Password').fill(PASSWORD);
}

test('a new visitor registers online, is signed in and gets a library card', async ({ page }) => {
  const username = `dewi-${unique()}`;

  await page.goto('/login');
  await page.getByRole('link', { name: 'Create an account' }).click();
  await expect(page.getByRole('heading', { name: 'Get your library card' })).toBeVisible();
  await fillRegistration(page, { name: 'Dewi Lestari', email: `${username}@example.com`, phone: '081298765432', username });
  await page.getByRole('button', { name: 'Create account' }).click();

  await expect(page.getByRole('heading', { name: /Welcome/ })).toBeVisible();
  await page.goto('/profile');
  await expect(page.getByRole('region', { name: 'Library card' })).toContainText(/LIB-[A-Z0-9]+/);
});

test('a member with a card from the desk links it online and sees the loans recorded at the desk', async ({ page, baseURL }) => {
  const id = unique();
  const email = `walk-in-${id}@example.com`;
  const librarian = await apiAs(baseURL, LIBRARIAN.username, LIBRARIAN.password);
  const member = await librarian.post('/api/members', {
    name: 'Bayu Saputra', dateOfBirth: '1990-07-01', email, phone: '081377788899',
  });
  const title = `Desk loan ${id}`;
  const book = await createBook(librarian, title);
  await librarian.post('/api/borrowed-books', {
    bookId: book.id, memberId: member.id, borrowDate: isoDaysFromToday(-2), dueDate: isoDaysFromToday(12),
  });
  await librarian.dispose();

  await page.goto('/register');
  await fillRegistration(page, { name: 'Bayu Saputra', email, phone: '081377788899', username: `bayu-${id}` });
  await page.getByLabel('I already have a library card (link it to this account)').check();
  await page.getByLabel('Library card ID').fill(member.libraryCardId);
  await page.getByRole('button', { name: 'Create account' }).click();

  await expect(page.getByRole('heading', { name: /Welcome/ })).toBeVisible();
  await page.goto('/profile');
  await expect(page.getByRole('region', { name: 'Library card' })).toContainText(member.libraryCardId);
  await page.goto('/my/loans');
  await expect(page.locator('main tr', { hasText: title })).toContainText('On loan');
});

test('a member who forgot their password gets a link by email and chooses a new one', async ({ page, baseURL, request }) => {
  const customer = await registerCustomer(baseURL);
  const email = `${customer.username}@example.com`;
  const newPassword = 'a-new-e2e-password';

  await page.goto('/login');
  await page.getByRole('link', { name: 'Forgot your password?' }).click();
  await page.getByLabel('Username or email').fill(email);
  await page.getByRole('button', { name: 'Send me a link' }).click();
  await expect(page.getByText('If an account matches, we have sent a link to its email address.')).toBeVisible();

  const mail = await latestEmailTo(email);
  expect(mail.subject).toBe('[Library] Reset your password');
  const link = mail.text.match(/https?:\/\/\S+\/reset-password\?token=[\w-]+/)?.[0];
  expect(link, mail.text).toBeTruthy();
  expect(new URL(link).origin).toBe(new URL(baseURL).origin);

  await page.goto(link);
  await expect(page).toHaveURL(/\/reset-password$/);
  await page.getByLabel('New password', { exact: true }).fill(newPassword);
  await page.getByLabel('New password again').fill(newPassword);
  await page.getByRole('button', { name: 'Save new password' }).click();
  await expect(page.getByText('Your password was changed, and you were signed out everywhere else.')).toBeVisible();

  await signIn(page, customer.username, newPassword);
  await request.get('/api/auth/me');
  const csrf = (await request.storageState()).cookies.find((c) => c.name === 'XSRF-TOKEN')?.value;
  const oldPassword = await request.post('/api/auth/login', {
    headers: { 'X-XSRF-TOKEN': csrf }, data: { username: customer.username, password: PASSWORD },
  });
  expect(oldPassword.status(), 'signing in with the old password').toBe(401);

  await page.goto(link);
  await page.getByLabel('New password', { exact: true }).fill('yet-another-password');
  await page.getByLabel('New password again').fill('yet-another-password');
  await page.getByRole('button', { name: 'Save new password' }).click();
  await expect(page.getByText('This link is invalid or has expired. Ask for a new one.')).toBeVisible();
});
