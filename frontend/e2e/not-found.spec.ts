import { randomUUID } from 'node:crypto';

import { expect, test } from './fixtures/test';

test.describe('404', () => {
  test('unknown address shows the not found page with a way back to the search', async ({ page }) => {
    await page.goto('/nie-ma-takiej-strony');

    await expect(page.getByRole('heading', { name: 'Tej strony tu nie ma' })).toBeVisible();
    await page.getByRole('link', { name: 'Wróć do kampanii w okolicy' }).click();
    await expect(page).toHaveURL(/\/campaigns$/);
    await expect(page.getByRole('heading', { name: 'Tej strony tu nie ma' })).toBeHidden();
  });

  test('unknown campaign shows that it does not exist', async ({ page }) => {
    await page.goto(`/campaign/${randomUUID()}`);

    const alert = page.getByRole('alert');
    await expect(alert.getByText('Nie ma takiej kampanii')).toBeVisible();
    await expect(alert.getByRole('link', { name: 'Wróć do mapy' })).toBeVisible();
  });
});
