import { test as base, expect, type Page } from '@playwright/test';

import { Api, type TestUser } from './api';
import { fulfillNominatim, fulfillTile, PLACE_LABEL, uniquePoint, type Point } from './geo';

const LOCATION_KEY = 'groupbuy.location';
const TOKEN_KEY = 'groupbuy.token';

interface Fixtures {
  /** Whether the browser starts with a chosen search location (no "Skąd szukamy?" dialog). */
  seedLocation: boolean;
  /** The test's own point: the browser location and the default pickup point of its campaigns. */
  point: Point;
  api: Api;
  /** Logs the user in: the token goes to localStorage once, then the page opens `path`. */
  signIn: (user: TestUser, path?: string) => Promise<void>;
  /** Whether the project is the phone one (layout with the map/list switch and bottom navigation). */
  phone: boolean;
  /** Requests to other hosts than the application, set up for every test (auto fixture). */
  network: void;
}

export const test = base.extend<Fixtures>({
  seedLocation: [true, { option: true }],

  // eslint-disable-next-line no-empty-pattern
  point: async ({}, use) => {
    await use(uniquePoint());
  },

  phone: async ({ isMobile }, use) => {
    await use(isMobile);
  },

  api: async ({ request, point }, use) => {
    await use(new Api(request, point));
  },

  /**
   * No traffic to public services (D34, D44): Nominatim and the map tiles get mock answers, any
   * other host is blocked, and a blocked request fails the test. Also the browser location of the
   * test and, unless the test turns it off, a search location stored as if chosen before.
   */
  network: [
    async ({ context, baseURL, point, seedLocation }, use) => {
      const appHost = new URL(baseURL!).host;
      const blocked: string[] = [];
      await context.route(
        (url) => url.host !== appHost,
        async (route) => {
          const url = new URL(route.request().url());
          if (url.host === 'nominatim.openstreetmap.org') {
            await fulfillNominatim(route);
          } else if (url.host.endsWith('tile.openstreetmap.org')) {
            await fulfillTile(route);
          } else {
            blocked.push(url.href);
            await route.abort('blockedbyclient');
          }
        },
      );

      await context.grantPermissions(['geolocation'], { origin: new URL(baseURL!).origin });
      await context.setGeolocation({ latitude: point.lat, longitude: point.lng, accuracy: 20 });

      if (seedLocation) {
        const state = {
          place: { ...point, label: PLACE_LABEL, source: 'gps', named: true },
          radiusKm: 5,
          recent: [],
        };
        await context.addInitScript(
          ({ key, value }) => {
            try {
              if (localStorage.getItem(key) === null) localStorage.setItem(key, value);
            } catch {
              // A document without storage (about:blank): nothing to seed.
            }
          },
          { key: LOCATION_KEY, value: JSON.stringify(state) },
        );
      }

      await use();

      expect(blocked, 'requests to hosts other than the application').toEqual([]);
    },
    { auto: true },
  ],

  signIn: async ({ page }, use) => {
    await use(async (user, path = '/campaigns') => {
      await openWithoutApp(page);
      await page.evaluate(({ key, token }) => localStorage.setItem(key, token), { key: TOKEN_KEY, token: user.token });
      await page.goto(path);
    });
  },
});

/** A document of the application's origin without the application: localStorage can be set before it starts. */
export async function openWithoutApp(page: Page) {
  await page.goto('/favicon.svg');
}

/**
 * Logs out as a person would: on a wide screen from the account menu in the header, on the phone
 * with the button at the bottom of "Moje kampanie".
 */
export async function logOut(page: Page, phone: boolean) {
  if (phone) {
    await page.goto('/dashboard');
    await page.getByRole('button', { name: 'Wyloguj się' }).click();
  } else {
    await page.getByRole('button', { name: /^Konto: / }).click();
    await page.getByRole('button', { name: 'Wyloguj się' }).click();
  }
  await expect(page).toHaveURL(/\/campaigns$/);
  // Logged out once the navigation offers logging in again.
  const login = phone
    ? page.getByRole('navigation', { name: 'Główna nawigacja' }).getByRole('link', { name: 'Konto' })
    : page.getByRole('banner').getByRole('link', { name: 'Zaloguj się' });
  await expect(login).toHaveAttribute('href', '/login');
}

/** The user is logged in: the account menu in the header, or "Moje kampanie" on the phone. */
export async function expectLoggedIn(page: Page, phone: boolean, displayName: string) {
  if (phone) {
    await page.goto('/dashboard');
    await expect(page.getByRole('heading', { name: 'Moje kampanie' })).toBeVisible();
    await expect(page.getByRole('button', { name: 'Wyloguj się' })).toBeVisible();
  } else {
    await expect(page.getByRole('button', { name: `Konto: ${displayName}` })).toBeVisible();
  }
}

export { expect };
