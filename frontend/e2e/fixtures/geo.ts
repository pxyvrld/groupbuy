import type { Route } from '@playwright/test';

export interface Point {
  lat: number;
  lng: number;
}

/** Kraków, where the demo data are (D43): test points keep away from it. */
const DEMO_CENTER: Point = { lat: 50.0614, lng: 19.9366 };

const KM_PER_DEGREE = 111.32;

/** Great-circle distance in km (spherical model, as in the frontend). */
export function distanceKm(a: Point, b: Point): number {
  const rad = Math.PI / 180;
  const dLat = (b.lat - a.lat) * rad;
  const dLng = (b.lng - a.lng) * rad;
  const h = Math.sin(dLat / 2) ** 2 + Math.cos(a.lat * rad) * Math.cos(b.lat * rad) * Math.sin(dLng / 2) ** 2;
  return 2 * 6371 * Math.asin(Math.min(1, Math.sqrt(h)));
}

/**
 * A random point of its own for one test, anywhere between 60° S and 60° N and far from the demo
 * data. Campaigns of other tests (also from earlier runs on the same database) are then practically
 * never within the search radius: two points closer than 10 km happen about once in a million pairs.
 */
export function uniquePoint(): Point {
  for (;;) {
    const point = { lat: Math.random() * 120 - 60, lng: Math.random() * 360 - 180 };
    if (distanceKm(point, DEMO_CENTER) > 500) {
      return { lat: round(point.lat), lng: round(point.lng) };
    }
  }
}

const round = (value: number) => Math.round(value * 1e6) / 1e6;

/** The point `km` kilometres north (positive) or south of `from`. */
export function north(from: Point, km: number): Point {
  return { lat: round(from.lat + km / KM_PER_DEGREE), lng: from.lng };
}

/** The point `km` kilometres east (positive) or west of `from`. */
export function east(from: Point, km: number): Point {
  return { lat: from.lat, lng: round(from.lng + km / (KM_PER_DEGREE * Math.cos((from.lat * Math.PI) / 180))) };
}

/** Name of the area for the user's location (zoom 14), as the frontend builds it from the mock. */
export const PLACE_LABEL = 'Osiedle Testowe, Testowo';
/** Address of a pickup point (zoom 18), as the frontend builds it from the mock. */
export const PICKUP_ADDRESS = 'Testowa 7, Testowo';

/** Answers Nominatim reverse geocoding (D34, D36) without leaving the test machine. */
export async function fulfillNominatim(route: Route): Promise<void> {
  const zoom = new URL(route.request().url()).searchParams.get('zoom');
  const address =
    zoom === '18'
      ? { road: 'Testowa', house_number: '7', city: 'Testowo' }
      : { suburb: 'Osiedle Testowe', city: 'Testowo' };
  await route.fulfill({ status: 200, contentType: 'application/json', body: JSON.stringify({ address }) });
}

/** A transparent 1×1 PNG in place of every map tile. */
const EMPTY_TILE = Buffer.from(
  'iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNkYAAAAAYAAjCB0C8AAAAASUVORK5CYII=',
  'base64',
);

export async function fulfillTile(route: Route): Promise<void> {
  await route.fulfill({ status: 200, contentType: 'image/png', body: EMPTY_TILE });
}
