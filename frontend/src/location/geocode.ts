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

function readCache(storage: Pick<Storage, 'getItem'>, key = CACHE_KEY): Cache {
  try {
    const parsed: unknown = JSON.parse(storage.getItem(key) ?? '{}');
    return parsed && typeof parsed === 'object' && !Array.isArray(parsed) ? (parsed as Cache) : {};
  } catch {
    return {};
  }
}

function writeCache(storage: Pick<Storage, 'setItem'>, cache: Cache, key = CACHE_KEY): void {
  const entries = Object.entries(cache);
  const trimmed = Object.fromEntries(entries.slice(Math.max(0, entries.length - CACHE_LIMIT)));
  try {
    storage.setItem(key, JSON.stringify(trimmed));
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

/*
 * Address of a pickup point (D36). Unlike the user's location, the pickup point is public (every
 * user sees it in the campaign), so the exact point is sent with zoom 18, which gives the street
 * and the house number. Still one request per click on the map, and cached by the point.
 */

const ADDRESS_CACHE_KEY = 'groupbuy.addresses';

/** About a metre: clicks on the same spot use the cached address. */
const addressKey = (lat: number, lng: number) => `${lat.toFixed(5)},${lng.toFixed(5)}`;

export function addressUrl(lat: number, lng: number): string {
  const params = new URLSearchParams({
    format: 'jsonv2',
    lat: lat.toFixed(6),
    lon: lng.toFixed(6),
    zoom: '18',
    addressdetails: '1',
    'accept-language': 'pl',
  });
  return `${NOMINATIM_REVERSE_URL}?${params.toString()}`;
}

export type NominatimStreetAddress = NominatimAddress &
  Partial<Record<'road' | 'pedestrian' | 'footway' | 'square' | 'house_number' | 'house_name', string>>;

/** "Królewska 57, Kraków" (or the place name and the city without a street); `null` without a street or a place. */
export function streetAddress(address: NominatimStreetAddress | undefined, name?: string): string | null {
  if (!address) {
    return null;
  }
  const street = address.road ?? address.pedestrian ?? address.square ?? address.footway;
  const city = address.city ?? address.town ?? address.village ?? address.municipality;
  const line = street ? [street, address.house_number].filter(Boolean).join(' ') : name || address.house_name;
  if (!line) {
    return null;
  }
  return city && city !== line ? `${line}, ${city}` : line;
}

/**
 * Suggested address of a pickup point, or `null` when the service gives none or fails; the
 * organizer then types it in.
 */
export async function reverseGeocodeAddress(
  lat: number,
  lng: number,
  deps: { fetch?: typeof fetch; storage?: Pick<Storage, 'getItem' | 'setItem'> } = {},
): Promise<string | null> {
  const storage = deps.storage ?? localStorage;
  const doFetch = deps.fetch ?? fetch;
  const key = addressKey(lat, lng);
  const cache = readCache(storage, ADDRESS_CACHE_KEY);
  if (cache[key]) {
    return cache[key];
  }
  try {
    const response = await doFetch(addressUrl(lat, lng), {
      headers: { Accept: 'application/json' },
      signal: AbortSignal.timeout(TIMEOUT_MS),
    });
    if (!response.ok) {
      return null;
    }
    const body = (await response.json()) as { address?: NominatimStreetAddress; name?: string };
    const address = streetAddress(body.address, body.name);
    if (address) {
      delete cache[key];
      cache[key] = address;
      writeCache(storage, cache, ADDRESS_CACHE_KEY);
    }
    return address;
  } catch {
    return null;
  }
}
