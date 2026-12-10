/**
 * Place name for a chosen point, from Nominatim reverse geocoding (D34).
 *
 * Privacy: the point is rounded to 2 decimal places (about 1 km) before it leaves the browser,
 * there is one request per choice, and names are cached by the rounded point, so choosing the same
 * area again sends nothing. The search itself always uses the precise point.
 */

export const NOMINATIM_REVERSE_URL = 'https://nominatim.openstreetmap.org/reverse';
const CACHE_KEY = 'groupbuy.placeNames';
const CACHE_LIMIT = 50;
const TIMEOUT_MS = 6000;

/** 50.06143 → 50.06 */
export function roundCoord(value: number): number {
  return Math.round(value * 100) / 100;
}

export function cacheKey(lat: number, lng: number): string {
  return `${roundCoord(lat).toFixed(2)},${roundCoord(lng).toFixed(2)}`;
}

export function reverseUrl(lat: number, lng: number): string {
  const params = new URLSearchParams({
    format: 'jsonv2',
    lat: roundCoord(lat).toFixed(2),
    lon: roundCoord(lng).toFixed(2),
    zoom: '14',
    'accept-language': 'pl',
  });
  return `${NOMINATIM_REVERSE_URL}?${params.toString()}`;
}

export type NominatimAddress = Partial<
  Record<
    | 'suburb'
    | 'city_district'
    | 'borough'
    | 'quarter'
    | 'neighbourhood'
    | 'city'
    | 'town'
    | 'village'
    | 'municipality'
    | 'county',
    string
  >
>;

/** "Dzielnica V Krowodrza" → "Krowodrza" (official names of Kraków districts). */
function stripDistrictPrefix(name: string): string {
  return name.replace(/^Dzielnica\s+[IVXLC]+\s+/i, '').trim();
}

/** "Krowodrza, Kraków" from a Nominatim address; `null` when it names no place. */
export function labelFromAddress(address: NominatimAddress | undefined): string | null {
  if (!address) {
    return null;
  }
  const rawArea = address.suburb ?? address.city_district ?? address.borough ?? address.quarter ?? address.neighbourhood;
  const area = rawArea ? stripDistrictPrefix(rawArea) : undefined;
  const city = address.city ?? address.town ?? address.village ?? address.municipality;
  if (area && city && area !== city) {
    return `${area}, ${city}`;
  }
  return city ?? area ?? address.county ?? null;
}

type Cache = Record<string, string>;

function readCache(storage: Pick<Storage, 'getItem'>): Cache {
  try {
    const parsed: unknown = JSON.parse(storage.getItem(CACHE_KEY) ?? '{}');
    return parsed && typeof parsed === 'object' && !Array.isArray(parsed) ? (parsed as Cache) : {};
  } catch {
    return {};
  }
}

function writeCache(storage: Pick<Storage, 'setItem'>, cache: Cache): void {
  const entries = Object.entries(cache);
  const trimmed = Object.fromEntries(entries.slice(Math.max(0, entries.length - CACHE_LIMIT)));
  try {
    storage.setItem(CACHE_KEY, JSON.stringify(trimmed));
  } catch {
    // Not cached: the next choice of this area asks again.
  }
}

/** Cached name for the area of a point, without any request. */
export function cachedPlaceName(lat: number, lng: number, storage: Pick<Storage, 'getItem'> = localStorage): string | null {
  return readCache(storage)[cacheKey(lat, lng)] ?? null;
}

/**
 * Name of the area of a point, or `null` when the service gives none or fails; the caller then
 * shows its fallback label.
 */
export async function reverseGeocode(
  lat: number,
  lng: number,
  deps: { fetch?: typeof fetch; storage?: Pick<Storage, 'getItem' | 'setItem'> } = {},
): Promise<string | null> {
  const storage = deps.storage ?? localStorage;
  const doFetch = deps.fetch ?? fetch;
  const key = cacheKey(lat, lng);
  const cache = readCache(storage);
  if (cache[key]) {
    return cache[key];
  }
  try {
    const response = await doFetch(reverseUrl(lat, lng), {
      headers: { Accept: 'application/json' },
      signal: AbortSignal.timeout(TIMEOUT_MS),
    });
    if (!response.ok) {
      return null;
    }
    const body = (await response.json()) as { address?: NominatimAddress };
    const label = labelFromAddress(body.address);
    if (label) {
      delete cache[key];
      cache[key] = label;
      writeCache(storage, cache);
    }
    return label;
  } catch {
    return null;
  }
}
