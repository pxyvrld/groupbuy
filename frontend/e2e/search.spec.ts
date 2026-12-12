import type { Locator, Page } from '@playwright/test';

import { shortId, times, type Api, type TestUser } from './fixtures/api';
import { east, north, PLACE_LABEL, type Point } from './fixtures/geo';
import { expect, test } from './fixtures/test';

/** The results panel ("Kampanie w okolicy" with the list); on the phone shown with "Lista". */
const resultsPanel = (page: Page) => page.getByRole('complementary', { name: 'Wyniki wyszukiwania' });

async function showList(page: Page, phone: boolean) {
  if (phone) {
    await page.getByRole('button', { name: 'Lista' }).click();
  }
  await expect(resultsPanel(page)).toBeVisible();
}

/**
 * Changes the filters: in the side panel on a wide screen, in the "Filtry" sheet on the phone
 * (closed with its "Pokaż …" button, back on the list).
 */
async function withFilters(page: Page, phone: boolean, change: (scope: Locator) => Promise<void>) {
  if (!phone) {
    await change(resultsPanel(page));
    return;
  }
  await page.getByRole('button', { name: /^Filtry/ }).click();
  const sheet = page.getByRole('dialog', { name: 'Filtry' });
  await change(sheet);
  await sheet.getByRole('button', { name: /^Pokaż \d+/ }).click();
  await expect(sheet).toBeHidden();
}

/** Titles of the campaigns on the list, in order, limited to the given ones (this test's campaigns). */
function listedTitles(page: Page, titles: string[]) {
  return async () => {
    const shown = await resultsPanel(page).getByRole('list').getByRole('heading', { level: 3 }).allTextContents();
    return shown.map((t) => t.trim()).filter((t) => titles.includes(t));
  };
}

interface Three {
  /** 0.8 km north, food, deadline in 5 days, created second. */
  near: string;
  /** 2.5 km east, garden, deadline in 2 days, created last. */
  middle: string;
  /** 4 km south, home, deadline in 4 days, created first. */
  far: string;
}

/** Three campaigns around the test's point whose order differs for every sort key. */
async function threeCampaigns(api: Api, point: Point): Promise<Three> {
  const organizer: TestUser = await api.createUser();
  const id = shortId();
  const far = await api.createCampaign(organizer, {
    title: `Świece sojowe ${id}`,
    category: 'HOME',
    pickup: { ...north(point, -4), address: 'Daleka 4, Testowo' },
    ...times(4 * 24),
  });
  const near = await api.createCampaign(organizer, {
    title: `Kawa ziarnista ${id}`,
    category: 'FOOD',
    pickup: { ...north(point, 0.8), address: 'Bliska 1, Testowo' },
    ...times(5 * 24),
  });
  const middle = await api.createCampaign(organizer, {
    title: `Ziemia do kwiatów ${id}`,
    category: 'GARDEN',
    pickup: { ...east(point, 2.5), address: 'Średnia 2, Testowo' },
    ...times(2 * 24),
  });
  return { near: near.title, middle: middle.title, far: far.title };
}

test.describe('UC04 Wyszukaj kampanie w promieniu (pierwsza wizyta)', () => {
  test.use({ seedLocation: false });

  test('uses the browser location, changes the radius and offers a larger one', async ({ page, api, point, phone }) => {
    const campaigns = await threeCampaigns(api, point);
    const titles = Object.values(campaigns);

    await page.goto('/campaigns');
    const dialog = page.getByRole('dialog', { name: 'Skąd szukamy?' });
    await expect(dialog).toBeVisible();
    await dialog.getByRole('button', { name: 'Użyj mojej lokalizacji' }).click();
    await expect(dialog).toBeHidden();
    await expect(page.getByRole('button', { name: new RegExp(PLACE_LABEL) })).toBeVisible();

    await showList(page, phone);
    const panel = resultsPanel(page);
    await expect(panel.getByText('3 kampanie w promieniu 5 km', { exact: true })).toBeVisible();
    await expect.poll(listedTitles(page, titles)).toEqual([campaigns.near, campaigns.middle, campaigns.far]);
    // The distance on the card: about 800 m (PostGIS measures on the spheroid, the test on a sphere).
    await expect(panel.getByText(/^\D*[78]\d0 m$/).first()).toBeVisible();

    await withFilters(page, phone, async (scope) => {
      await scope.getByRole('button', { name: '1 km', exact: true }).click();
    });
    await expect(panel.getByText('1 kampania w promieniu 1 km', { exact: true })).toBeVisible();
    await expect.poll(listedTitles(page, titles)).toEqual([campaigns.near]);

    // UC04 4a: nothing within the radius, the search offers a larger one.
    await withFilters(page, phone, async (scope) => {
      await scope.getByRole('slider', { name: 'Promień wyszukiwania' }).fill('0.5');
    });
    await expect(panel.getByText('W promieniu 0,5 km nikt jeszcze nie zbiera')).toBeVisible();
    await panel.getByRole('button', { name: 'Zwiększ do 20 km' }).click();
    await expect(panel.getByText('3 kampanie w promieniu 20 km', { exact: true })).toBeVisible();
  });

  test('a point chosen on the map shows the demo campaigns there (read only)', async ({ page, phone }) => {
    await page.goto('/campaigns');
    const dialog = page.getByRole('dialog', { name: 'Skąd szukamy?' });
    await dialog.getByRole('button', { name: 'Wskaż punkt na mapie' }).click();

    // Before a choice the map shows Kraków, where the demo data are (D43).
    const banner = page.getByRole('status').filter({ hasText: 'Kliknij na mapie, aby wybrać punkt' });
    await expect(banner).toBeVisible();
    await page.getByRole('region', { name: 'Mapa' }).click();
    await expect(banner).toBeHidden();
    await expect(page.getByRole('button', { name: new RegExp(PLACE_LABEL) })).toBeVisible();

    await showList(page, phone);
    await expect(resultsPanel(page).getByText(/^[1-9]\d* kampani(a|e|i) w promieniu 5 km$/)).toBeVisible();
    await expect(resultsPanel(page).getByRole('list').getByRole('heading', { level: 3 }).first()).toBeVisible();
  });
});

test.describe('UC05 Filtruj i sortuj kampanie', () => {
  test('category, phrase and every sort order', async ({ page, api, point, phone }) => {
    const campaigns = await threeCampaigns(api, point);
    const titles = Object.values(campaigns);
    const listed = listedTitles(page, titles);

    await page.goto('/campaigns');
    await showList(page, phone);
    await expect.poll(listed).toEqual([campaigns.near, campaigns.middle, campaigns.far]);

    // Sort: deadline, newest, and back to distance (the default).
    await withFilters(page, phone, async (scope) => {
      await scope.getByLabel('Sortuj').selectOption({ label: 'Kończące się wkrótce' });
    });
    await expect(page).toHaveURL(/sort=deadline/);
    await expect.poll(listed).toEqual([campaigns.middle, campaigns.far, campaigns.near]);

    await withFilters(page, phone, async (scope) => {
      await scope.getByLabel('Sortuj').selectOption({ label: 'Najnowsze' });
    });
    await expect.poll(listed).toEqual([campaigns.middle, campaigns.near, campaigns.far]);

    await withFilters(page, phone, async (scope) => {
      await scope.getByLabel('Sortuj').selectOption({ label: 'Najbliżej' });
    });
    await expect.poll(listed).toEqual([campaigns.near, campaigns.middle, campaigns.far]);

    // Category: only the garden campaign, then all again.
    await withFilters(page, phone, async (scope) => {
      const categories = scope.getByRole('group', { name: 'Kategoria' });
      await categories.getByRole('button', { name: 'Ogród' }).click();
      await expect(categories.getByRole('button', { name: 'Ogród' })).toHaveAttribute('aria-pressed', 'true');
    });
    await expect(page).toHaveURL(/category=GARDEN/);
    await expect.poll(listed).toEqual([campaigns.middle]);

    await withFilters(page, phone, async (scope) => {
      await scope.getByRole('group', { name: 'Kategoria' }).getByRole('button', { name: 'Wszystkie' }).click();
    });
    await expect.poll(listed).toEqual([campaigns.near, campaigns.middle, campaigns.far]);

    // Phrase from the title.
    await withFilters(page, phone, async (scope) => {
      await scope.getByLabel('Szukaj po nazwie').fill('świece sojowe');
    });
    await expect.poll(listed).toEqual([campaigns.far]);
    await expect(page).toHaveURL(/q=/);
  });
});

/**
 * The price label of a campaign's pin. The pin is a Leaflet marker with the campaign's title; its
 * anchor has no size, so the click goes to the label drawn inside it.
 */
const pin = (page: Page, title: string) =>
  page.getByRole('region', { name: 'Mapa' }).getByTitle(title, { exact: true }).locator('span').first();

test.describe('UC04 karta i pinezka na mapie', () => {
  /** Two campaigns far enough apart for separate pins also on the phone's narrow map. */
  async function twoCampaigns(api: Api, point: Point) {
    const organizer = await api.createUser();
    const id = shortId();
    const first = await api.createCampaign(organizer, {
      title: `Jabłka ${id}`,
      pickup: { ...north(point, 1.5), address: 'Sadowa 1, Testowo' },
    });
    const second = await api.createCampaign(organizer, {
      title: `Jajka ${id}`,
      basePrice: 25,
      priceTiers: [{ minParticipants: 2, unitPrice: 20 }],
      pickup: { ...east(point, 4), address: 'Kurza 4, Testowo' },
    });
    return { first, second };
  }

  test('desktop: a card shows its pin, a pin selects its card', async ({ page, api, point, phone }) => {
    test.skip(phone, 'On the phone the list and the map are separate views.');
    const { first, second } = await twoCampaigns(api, point);
    const map = page.getByRole('region', { name: 'Mapa' });
    const panel = resultsPanel(page);

    await page.goto('/campaigns');
    const firstCard = panel.getByRole('button', { name: `Pokaż na mapie: ${first.title}` });
    const secondCard = panel.getByRole('button', { name: `Pokaż na mapie: ${second.title}` });

    // Card → pin: the popup of the campaign opens over its pin.
    await firstCard.click();
    await expect(firstCard).toHaveAttribute('aria-pressed', 'true');
    await expect(map.getByRole('heading', { level: 3, name: first.title })).toBeVisible();

    // Pin → card: the other campaign's card becomes the selected one.
    await pin(page, second.title).click();
    await expect(secondCard).toHaveAttribute('aria-pressed', 'true');
    await expect(firstCard).toHaveAttribute('aria-pressed', 'false');
    await expect(map.getByRole('heading', { level: 3, name: second.title })).toBeVisible();

    await map.getByRole('link', { name: 'Zobacz szczegóły' }).click();
    await expect(page).toHaveURL(new RegExp(`/campaign/${second.id}$`));
  });

  test('phone: a pin shows its campaign under the map', async ({ page, api, point, phone }) => {
    test.skip(!phone, 'The card under the map is the phone layout.');
    const { first, second } = await twoCampaigns(api, point);
    const map = page.getByRole('region', { name: 'Mapa' });

    await page.goto('/campaigns');
    // At first the nearest campaign is under the map.
    await expect(map.getByRole('link', { name: new RegExp(first.title) })).toBeVisible();

    await pin(page, second.title).click();
    const card = map.getByRole('link', { name: new RegExp(second.title) });
    await expect(card).toBeVisible();
    await expect(map.getByRole('link', { name: new RegExp(first.title) })).toBeHidden();

    await card.click();
    await expect(page).toHaveURL(new RegExp(`/campaign/${second.id}$`));
    await expect(page.getByRole('heading', { level: 1, name: second.title })).toBeVisible();
  });
});
