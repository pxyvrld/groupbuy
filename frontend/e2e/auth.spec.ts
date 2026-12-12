import { randomUUID } from 'node:crypto';

import { PASSWORD } from './fixtures/api';
import { expect, expectLoggedIn, logOut, test } from './fixtures/test';

test.describe('UC01 Zarejestruj konto', () => {
  test('registers a new account after fixing a too short password', async ({ page, phone }) => {
    const email = `e2e-${randomUUID()}@groupbuy.test`;
    await page.goto('/signup');

    await page.getByLabel('Nazwa', { exact: true }).fill('Ala Testowa');
    await page.getByLabel('E-mail', { exact: true }).fill(email);
    await page.getByLabel('Hasło', { exact: true }).fill('krotkie');
    await page.getByRole('button', { name: 'Załóż konto' }).click();
    await expect(page.getByText('Hasło musi mieć co najmniej 8 znaków.')).toBeVisible();
    await expect(page).toHaveURL(/\/signup$/);

    await page.getByLabel('Hasło', { exact: true }).fill(PASSWORD);
    await page.getByRole('button', { name: 'Załóż konto' }).click();

    // Registration logs in at once and returns to the search.
    await expect(page).toHaveURL(/\/campaigns$/);
    await expectLoggedIn(page, phone, 'Ala Testowa');
  });

  test('refuses an e-mail that already has an account', async ({ page, api }) => {
    const existing = await api.createUser();
    await page.goto('/signup');

    await page.getByLabel('Nazwa', { exact: true }).fill('Ktoś Inny');
    await page.getByLabel('E-mail', { exact: true }).fill(existing.email.toUpperCase());
    await page.getByLabel('Hasło', { exact: true }).fill(PASSWORD);
    await page.getByRole('button', { name: 'Załóż konto' }).click();

    await expect(page.getByLabel('E-mail', { exact: true })).toHaveAttribute('aria-invalid', 'true');
    await expect(page).toHaveURL(/\/signup$/);
  });
});

test.describe('UC02 Zaloguj się', () => {
  test('wrong password is refused, the right one logs in, logout logs out', async ({ page, api, phone }) => {
    const user = await api.createUser();
    await page.goto('/login');

    await page.getByLabel('E-mail', { exact: true }).fill(user.email);
    await page.getByLabel('Hasło', { exact: true }).fill('zle-haslo-123');
    await page.getByRole('button', { name: 'Zaloguj się' }).click();
    await expect(page.getByText('Nieprawidłowy e-mail lub hasło.')).toBeVisible();
    await expect(page).toHaveURL(/\/login$/);

    await page.getByLabel('Hasło', { exact: true }).fill(user.password);
    await page.getByRole('button', { name: 'Zaloguj się' }).click();
    await expect(page).toHaveURL(/\/campaigns$/);
    await expectLoggedIn(page, phone, user.displayName);

    await logOut(page, phone);

    // A guest is sent to the login page, without the note about an expired session.
    await page.goto('/dashboard');
    await expect(page).toHaveURL(/\/login$/);
    await expect(page.getByText('Sesja wygasła. Zaloguj się ponownie.')).toBeHidden();
  });

  test('a rejected token sends the user to log in again and back', async ({ page, api, signIn }) => {
    const user = await api.createUser();
    // A token with a changed signature: the API answers INVALID_TOKEN, as for an expired one (D30).
    const signature = user.token.slice(-8);
    const broken = { ...user, token: user.token.slice(0, -8) + [...signature].reverse().join('') };
    expect(broken.token).not.toBe(user.token);

    await signIn(broken, '/dashboard');

    await expect(page).toHaveURL(/\/login$/);
    await expect(page.getByText('Sesja wygasła. Zaloguj się ponownie.')).toBeVisible();

    // Shown once: a reload of the login page does not bring the note back.
    await page.reload();
    await expect(page.getByRole('button', { name: 'Zaloguj się' })).toBeVisible();
    await expect(page.getByText('Sesja wygasła. Zaloguj się ponownie.')).toBeHidden();

    await page.getByLabel('E-mail', { exact: true }).fill(user.email);
    await page.getByLabel('Hasło', { exact: true }).fill(user.password);
    await page.getByRole('button', { name: 'Zaloguj się' }).click();
    await expect(page).toHaveURL(/\/dashboard$/);
    await expect(page.getByRole('heading', { name: 'Moje kampanie' })).toBeVisible();
  });
});
