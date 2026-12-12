import path from 'node:path';

import type { Page } from '@playwright/test';

import { FIXTURES_DIR, localInput, shortId } from './fixtures/api';
import { PICKUP_ADDRESS } from './fixtures/geo';
import { expect, test } from './fixtures/test';

const DAY = 24 * 3_600_000;

/** The heading of the current step of the wizard. */
const stepHeading = (page: Page, name: string) => page.getByRole('heading', { level: 2, name: new RegExp(`${name}$`) });

/** "Dalej" checks the step and stays on it when something is wrong. */
async function nextIsRefused(page: Page, step: string, message: string) {
  await page.getByRole('button', { name: 'Dalej' }).click();
  await expect(page.getByText(message, { exact: true })).toBeVisible();
  await expect(stepHeading(page, step)).toBeVisible();
}

test.describe('UC10 Utwórz kampanię, UC11 Wskaż punkt odbioru na mapie', () => {
  test('creates a campaign with a photo after fixing the price tiers', async ({ page, api, signIn }) => {
    const organizer = await api.createUser();
    const title = `Sadzonki pomidorów ${shortId()}`;
    await signIn(organizer, '/create');
    await expect(page.getByRole('heading', { level: 1, name: 'Nowa kampania' })).toBeVisible();

    // Step 1: product.
    await page.getByRole('button', { name: 'Dalej' }).click();
    await expect(page.getByText('Podaj nazwę produktu.')).toBeVisible();
    await expect(page.getByText('Wybierz kategorię.')).toBeVisible();
    await page.getByLabel('Nazwa produktu').fill(title);
    await page.getByLabel('Kategoria').selectOption({ label: 'Ogród' });
    await page.getByLabel('Opis (opcjonalnie)').fill('Rozsada z lokalnej szklarni, odbiór w doniczkach.');

    // A file that is not a photo is refused before sending (UC10 2a), a PNG is sent and shown.
    const photoInput = page.getByLabel(/wybierz plik|wybierz z galerii/);
    await photoInput.setInputFiles(path.join(FIXTURES_DIR, 'nie-zdjecie.txt'));
    await expect(page.getByText('To nie jest zdjęcie JPEG, PNG ani WebP. Wybierz inny plik.')).toBeVisible();
    await photoInput.setInputFiles(path.join(FIXTURES_DIR, 'produkt.png'));
    await expect(page.getByRole('img', { name: 'Podgląd zdjęcia produktu' })).toBeVisible();
    await expect(page.getByRole('progressbar', { name: 'Wysyłanie zdjęcia' })).toBeHidden();
    await expect(page.getByText('To nie jest zdjęcie JPEG, PNG ani WebP. Wybierz inny plik.')).toBeHidden();
    await page.getByRole('button', { name: 'Dalej' }).click();

    // Step 2: tiers and limits, every rule refused on its own.
    await expect(stepHeading(page, 'Progi cenowe i limity')).toBeVisible();
    await page.getByLabel('Cena bazowa (zł)').fill('40');
    await page.getByLabel('Minimum uczestników').fill('5');
    await page.getByLabel('Limit miejsc').fill('3');
    await page.getByLabel('Próg 1: od liczby osób').fill('5');
    await page.getByLabel('Próg 1: cena za sztukę w zł').fill('45');
    await nextIsRefused(page, 'Progi cenowe i limity', 'Limit miejsc nie może być mniejszy niż minimum uczestników.');
    await page.getByLabel('Limit miejsc').fill('20');
    await nextIsRefused(page, 'Progi cenowe i limity', 'Cena progu musi być niższa niż cena bazowa (40,00 zł).');
    await page.getByLabel('Próg 1: cena za sztukę w zł').fill('35');

    await page.getByRole('button', { name: 'Dodaj próg' }).click();
    await page.getByLabel('Próg 2: od liczby osób').fill('5');
    await page.getByLabel('Próg 2: cena za sztukę w zł').fill('30');
    await nextIsRefused(page, 'Progi cenowe i limity', 'Próg musi być większy niż poprzedni (5).');
    await page.getByLabel('Próg 2: od liczby osób').fill('25');
    await nextIsRefused(page, 'Progi cenowe i limity', 'Próg nie może przekraczać limitu miejsc (20).');
    await page.getByLabel('Próg 2: od liczby osób').fill('10');
    await page.getByLabel('Próg 2: cena za sztukę w zł').fill('36');
    await nextIsRefused(
      page,
      'Progi cenowe i limity',
      'Cena w kolejnym progu musi być niższa niż w poprzednim (35,00 zł).',
    );
    await page.getByLabel('Próg 2: cena za sztukę w zł').fill('30');
    await page.getByRole('button', { name: 'Dalej' }).click();

    // Step 3: the point in the middle of the map (the map's own button), the address from (mocked)
    // OpenStreetMap.
    await expect(stepHeading(page, 'Punkt i termin odbioru')).toBeVisible();
    await page.getByRole('button', { name: 'Dalej' }).click();
    await expect(page.getByText('Kliknij na mapie, gdzie będzie punkt odbioru.')).toBeVisible();
    await page.getByRole('button', { name: 'Ustaw punkt odbioru w środku mapy' }).click();
    await expect(page.getByLabel('Adres punktu odbioru')).toHaveValue(PICKUP_ADDRESS);

    await page.getByLabel('Koniec zbiórki').fill(localInput(new Date(Date.now() - DAY)));
    await nextIsRefused(page, 'Punkt i termin odbioru', 'Termin zbiórki musi być w przyszłości.');
    await page.getByLabel('Koniec zbiórki').fill(localInput(new Date(Date.now() + 5 * DAY)));
    await page.getByLabel('Odbiór', { exact: true }).fill(localInput(new Date(Date.now() + 6 * DAY)));
    await page.getByRole('button', { name: 'Dalej' }).click();

    // Step 4: summary, then the new campaign.
    await expect(stepHeading(page, 'Podsumowanie')).toBeVisible();
    await expect(page.getByText('od 5 osób: 35 zł, od 10 osób: 30 zł')).toBeVisible();
    await expect(page.getByText('minimum 5, limit 20')).toBeVisible();
    await page.getByRole('button', { name: 'Utwórz kampanię' }).click();

    await expect(page).toHaveURL(/\/campaign\/[0-9a-f-]{36}$/);
    await expect(page.getByRole('heading', { level: 1, name: title })).toBeVisible();
    await expect(page.getByRole('img', { name: title })).toBeVisible();
    await expect(page.getByText('To Twoja kampania')).toBeVisible();
    await expect(page.getByRole('region', { name: 'Punkt odbioru' }).getByText(PICKUP_ADDRESS)).toBeVisible();
  });
});

test.describe('UC11 Wskaż punkt odbioru na mapie', () => {
  test('a click on the map sets the pickup point and suggests its address', async ({ page, api, signIn }) => {
    const organizer = await api.createUser();
    await signIn(organizer, '/create');

    await page.getByLabel('Nazwa produktu').fill(`Ziemniaki ${shortId()}`);
    await page.getByLabel('Kategoria').selectOption({ label: 'Żywność' });
    await page.getByRole('button', { name: 'Dalej' }).click();
    await page.getByLabel('Cena bazowa (zł)').fill('20');
    await page.getByLabel('Minimum uczestników').fill('2');
    await page.getByLabel('Limit miejsc').fill('10');
    await page.getByLabel('Próg 1: od liczby osób').fill('5');
    await page.getByLabel('Próg 1: cena za sztukę w zł').fill('15');
    await page.getByRole('button', { name: 'Dalej' }).click();

    await expect(stepHeading(page, 'Punkt i termin odbioru')).toBeVisible();
    const map = page.getByRole('region', { name: 'Mapa: wybór punktu odbioru' });
    await expect(page.getByLabel('Adres punktu odbioru')).toHaveValue('');
    await map.click({ position: { x: 60, y: 80 } });
    await expect(page.getByLabel('Adres punktu odbioru')).toHaveValue(PICKUP_ADDRESS);

    await page.getByRole('button', { name: 'Dalej' }).click();
    await expect(stepHeading(page, 'Podsumowanie')).toBeVisible();
    await expect(page.getByRole('definition').filter({ hasText: PICKUP_ADDRESS })).toBeVisible();
  });
});

test.describe('UC12 Edytuj kampanię', () => {
  /** From the details to the summary of the edit form and saved. */
  async function saveEdit(page: Page) {
    for (const step of ['Progi cenowe i limity', 'Punkt i termin odbioru', 'Podsumowanie']) {
      await page.getByRole('button', { name: 'Dalej' }).click();
      await expect(stepHeading(page, step)).toBeVisible();
    }
    await page.getByRole('button', { name: 'Zapisz zmiany' }).click();
  }

  test('the organizer edits a campaign nobody has joined', async ({ page, api, signIn }) => {
    const organizer = await api.createUser();
    const campaign = await api.createCampaign(organizer);
    const title = `Miód lipowy ${shortId()}`;

    await signIn(organizer, `/campaign/${campaign.id}`);
    await expect(page.getByText('Edytować możesz, dopóki nikt nie dołączył.')).toBeVisible();
    await page.getByRole('link', { name: 'Edytuj' }).click();

    await expect(page.getByRole('heading', { level: 1, name: 'Edycja kampanii' })).toBeVisible();
    await expect(page.getByLabel('Nazwa produktu')).toHaveValue(campaign.title);
    await page.getByLabel('Nazwa produktu').fill(title);
    await saveEdit(page);

    await expect(page).toHaveURL(new RegExp(`/campaign/${campaign.id}$`));
    await expect(page.getByRole('heading', { level: 1, name: title })).toBeVisible();
  });

  test('editing is locked once someone has joined', async ({ page, api, signIn }) => {
    const organizer = await api.createUser();
    const campaign = await api.createCampaign(organizer);
    await api.join(await api.createUser(), campaign.id);

    await signIn(organizer, `/campaign/${campaign.id}`);
    await expect(page.getByText('Ktoś już dołączył, więc kampanii nie można edytować.')).toBeVisible();
    await expect(page.getByRole('link', { name: 'Edytuj' })).toBeHidden();

    await page.goto(`/campaign/${campaign.id}/edit`);
    await expect(page.getByText('Tej kampanii nie można już edytować')).toBeVisible();
    await expect(page.getByRole('link', { name: 'Zobacz kampanię' })).toBeVisible();
  });

  test('saving is refused when someone joins while the form is open', async ({ page, api, signIn }) => {
    const organizer = await api.createUser();
    const campaign = await api.createCampaign(organizer);

    await signIn(organizer, `/campaign/${campaign.id}/edit`);
    await expect(page.getByLabel('Nazwa produktu')).toHaveValue(campaign.title);
    await page.getByLabel('Nazwa produktu').fill(`${campaign.title} (zmiana)`);

    await api.join(await api.createUser(), campaign.id);
    await saveEdit(page);

    await expect(page.getByText(/Kampanii nie można już edytować/)).toBeVisible();
    await expect(page).toHaveURL(new RegExp(`/campaign/${campaign.id}/edit$`));
    expect((await api.campaign(campaign.id)).title).toBe(campaign.title);
  });
});
