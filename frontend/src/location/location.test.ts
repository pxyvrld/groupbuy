import { describe, expect, it, vi } from 'vitest';

import {
  addressUrl,
  cacheKey,
  cachedPlaceName,
  labelFromAddress,
  reverseGeocode,
  reverseGeocodeAddress,
  reverseUrl,
  roundCoord,
  streetAddress,
} from './geocode';
import { addRecent, distanceKm, EMPTY_STATE, loadLocationState, RECENT_LIMIT, saveLocationState, type RecentPlace } from './storage';

class MemoryStorage {
  items = new Map<string, string>();
  getItem(key: string) {
    return this.items.get(key) ?? null;
  }
  setItem(key: string, value: string) {
    this.items.set(key, value);
  }
}

describe('roundCoord', () => {
  it.each([
    [50.06143, 50.06],
    [19.93661, 19.94],
    [-0.005, -0],
    [50.065, 50.07],
  ])('%s → %s', (value, expected) => {
    expect(roundCoord(value)).toBeCloseTo(expected, 10);
  });
});

describe('reverseUrl', () => {
  it('sends only the rounded point, Polish names and district zoom (D34)', () => {
    const url = new URL(reverseUrl(50.061437, 19.936621));
    expect(url.origin + url.pathname).toBe('https://nominatim.openstreetmap.org/reverse');
    expect(url.searchParams.get('lat')).toBe('50.06');
    expect(url.searchParams.get('lon')).toBe('19.94');
    expect(url.searchParams.get('zoom')).toBe('14');
    expect(url.searchParams.get('accept-language')).toBe('pl');
    expect(url.searchParams.get('format')).toBe('jsonv2');
  });
});

describe('labelFromAddress', () => {
  it.each([
    [{ suburb: 'Krowodrza', city: 'Kraków' }, 'Krowodrza, Kraków'],
    [{ city_district: 'Dzielnica V Krowodrza', quarter: 'Łobzów', city: 'Kraków' }, 'Krowodrza, Kraków'],
    [{ quarter: 'Łobzów', city: 'Kraków' }, 'Łobzów, Kraków'],
    [{ village: 'Zielonki', county: 'powiat krakowski' }, 'Zielonki'],
    [{ town: 'Wieliczka' }, 'Wieliczka'],
    [{ suburb: 'Kraków', city: 'Kraków' }, 'Kraków'],
    [{ county: 'powiat tatrzański' }, 'powiat tatrzański'],
    [{}, null],
    [undefined, null],
  ])('%j → %s', (address, expected) => {
    expect(labelFromAddress(address)).toBe(expected);
  });
});

describe('reverseGeocode', () => {
  const okResponse = () =>
    new Response(JSON.stringify({ address: { suburb: 'Krowodrza', city: 'Kraków' } }), { status: 200 });

  it('asks once and then answers from the cache of the rounded point', async () => {
    const storage = new MemoryStorage();
    const fetchMock = vi.fn().mockImplementation(async () => okResponse());

    await expect(reverseGeocode(50.0614, 19.9366, { fetch: fetchMock, storage })).resolves.toBe('Krowodrza, Kraków');
    // Another point in the same ~1 km cell.
    await expect(reverseGeocode(50.0601, 19.9412, { fetch: fetchMock, storage })).resolves.toBe('Krowodrza, Kraków');
    expect(fetchMock).toHaveBeenCalledTimes(1);
    expect(cachedPlaceName(50.0614, 19.9366, storage)).toBe('Krowodrza, Kraków');
    expect(cacheKey(50.0614, 19.9366)).toBe('50.06,19.94');
  });

  it('gives null on an error response or a failed request, and caches nothing', async () => {
    const storage = new MemoryStorage();
    const failing = vi.fn().mockResolvedValueOnce(new Response('', { status: 429 })).mockRejectedValueOnce(new TypeError('offline'));

    await expect(reverseGeocode(50, 20, { fetch: failing, storage })).resolves.toBeNull();
    await expect(reverseGeocode(50, 20, { fetch: failing, storage })).resolves.toBeNull();
    expect(storage.items.size).toBe(0);
  });
});

describe('reverseGeocodeAddress (D36)', () => {
  const okResponse = () =>
    new Response(
      JSON.stringify({
        name: 'Spiżarnia',
        address: { road: 'Królewska', house_number: '57', suburb: 'Krowodrza', city: 'Kraków' },
      }),
      { status: 200 },
    );

  it('sends the exact pickup point with street zoom and Polish names', () => {
    const url = new URL(addressUrl(50.070512, 19.923456));
    expect(url.origin + url.pathname).toBe('https://nominatim.openstreetmap.org/reverse');
    expect(url.searchParams.get('lat')).toBe('50.070512');
    expect(url.searchParams.get('lon')).toBe('19.923456');
    expect(url.searchParams.get('zoom')).toBe('18');
    expect(url.searchParams.get('format')).toBe('jsonv2');
    expect(url.searchParams.get('accept-language')).toBe('pl');
  });

  it('builds the street, the house number and the city', () => {
    expect(streetAddress({ road: 'Królewska', house_number: '57', city: 'Kraków' })).toBe('Królewska 57, Kraków');
    expect(streetAddress({ road: 'Królewska', town: 'Wieliczka' })).toBe('Królewska, Wieliczka');
    expect(streetAddress({ city: 'Kraków' }, 'Rynek Główny')).toBe('Rynek Główny, Kraków');
    expect(streetAddress({ city: 'Kraków' })).toBeNull();
    expect(streetAddress(undefined)).toBeNull();
  });

  it('asks once per point and then answers from the cache', async () => {
    const storage = new MemoryStorage();
    const fetchMock = vi.fn().mockImplementation(async () => okResponse());

    await expect(reverseGeocodeAddress(50.0705, 19.9235, { fetch: fetchMock, storage })).resolves.toBe(
      'Królewska 57, Kraków',
    );
    await expect(reverseGeocodeAddress(50.0705, 19.9235, { fetch: fetchMock, storage })).resolves.toBe(
      'Królewska 57, Kraków',
    );
    expect(fetchMock).toHaveBeenCalledTimes(1);
    // A different point is a new question: the address is exact, not of the area.
    await reverseGeocodeAddress(50.0712, 19.9235, { fetch: fetchMock, storage });
    expect(fetchMock).toHaveBeenCalledTimes(2);
    // Separate from the place names of D34.
    expect(cachedPlaceName(50.0705, 19.9235, storage)).toBeNull();
  });

  it('gives null on an error and caches nothing', async () => {
    const storage = new MemoryStorage();
    const failing = vi
      .fn()
      .mockResolvedValueOnce(new Response('', { status: 500 }))
      .mockRejectedValueOnce(new TypeError('offline'));

    await expect(reverseGeocodeAddress(50, 20, { fetch: failing, storage })).resolves.toBeNull();
    await expect(reverseGeocodeAddress(50, 20, { fetch: failing, storage })).resolves.toBeNull();
    expect(storage.items.size).toBe(0);
  });
});

describe('location storage', () => {
  const place = (lat: number, lng: number, label = 'Punkt', radiusKm = 5): RecentPlace => ({
    lat,
    lng,
    label,
    source: 'map',
    named: false,
    radiusKm,
  });

  it('saves and reads the state', () => {
    const storage = new MemoryStorage();
    const current = { lat: 50.06, lng: 19.94, label: 'Punkt', source: 'map' as const, named: false };
    const state = { place: current, radiusKm: 20, recent: [place(50.06, 19.94)] };
    saveLocationState(storage, state);
    expect(loadLocationState(storage)).toEqual(state);
  });

  it.each([
    ['nothing saved', null],
    ['not JSON', '{oops'],
    ['wrong shape', JSON.stringify({ place: { lat: 'x' }, radiusKm: 5, recent: [] })],
    ['latitude out of range', JSON.stringify({ place: { ...place(95, 19), radiusKm: undefined }, radiusKm: 5, recent: [] })],
  ])('ignores %s', (_, raw) => {
    const storage = new MemoryStorage();
    if (raw !== null) storage.setItem('groupbuy.location', raw);
    expect(loadLocationState(storage)).toEqual(EMPTY_STATE);
  });

  it('brings a saved radius back into 0.5–50 km', () => {
    const storage = new MemoryStorage();
    storage.setItem('groupbuy.location', JSON.stringify({ place: null, radiusKm: 120, recent: [] }));
    expect(loadLocationState(storage).radiusKm).toBe(50);
  });

  it('puts the newest pick first and replaces the same place', () => {
    const recent = [place(50.06, 19.94, 'A'), place(50.1, 20.0, 'B')];
    // 50 m from A: the same place, now with another radius.
    const updated = addRecent(recent, place(50.0604, 19.94, 'A2', 1));
    expect(updated.map((r) => r.label)).toEqual(['A2', 'B']);
  });

  it(`keeps at most ${RECENT_LIMIT} picks`, () => {
    let recent: RecentPlace[] = [];
    for (let i = 0; i < 8; i++) {
      recent = addRecent(recent, place(50 + i * 0.1, 20, `P${i}`));
    }
    expect(recent.map((r) => r.label)).toEqual(['P7', 'P6', 'P5', 'P4', 'P3']);
  });

  it('measures distance in km', () => {
    // Kraków Rynek to Wieliczka: about 12 km.
    expect(distanceKm({ lat: 50.0614, lng: 19.9366 }, { lat: 49.987, lng: 20.0647 })).toBeCloseTo(12.6, 0);
  });
});
