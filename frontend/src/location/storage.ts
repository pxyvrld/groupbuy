import { z } from 'zod';

import { RADIUS_DEFAULT, clampRadius } from '../lib/radius';

/**
 * The search location lives only in this browser (D24): the current choice, its radius and a short
 * list of recent choices. Nothing here is sent to the backend except as search parameters.
 */

const STORAGE_KEY = 'groupbuy.location';
export const RECENT_LIMIT = 5;
/** Two picks closer than this are the same place in the recent list. */
const SAME_PLACE_KM = 0.1;

const placeSchema = z.object({
  lat: z.number().min(-90).max(90),
  lng: z.number().min(-180).max(180),
  label: z.string().min(1).max(200),
  source: z.enum(['gps', 'map']),
  /** Whether the label is a place name, not the fallback. */
  named: z.boolean().default(false),
});

const recentSchema = placeSchema.extend({ radiusKm: z.number() });

const stateSchema = z.object({
  place: placeSchema.nullable(),
  radiusKm: z.number(),
  recent: z.array(recentSchema),
});

export type Place = z.infer<typeof placeSchema>;
export type RecentPlace = z.infer<typeof recentSchema>;
export type LocationState = z.infer<typeof stateSchema>;

export const EMPTY_STATE: LocationState = { place: null, radiusKm: RADIUS_DEFAULT, recent: [] };

/** Reads the saved state; missing, unreadable or invalid data gives the empty state. */
export function loadLocationState(storage: Pick<Storage, 'getItem'>): LocationState {
  try {
    const raw = storage.getItem(STORAGE_KEY);
    if (!raw) {
      return EMPTY_STATE;
    }
    const parsed = stateSchema.safeParse(JSON.parse(raw));
    if (!parsed.success) {
      return EMPTY_STATE;
    }
    const recent = parsed.data.recent.slice(0, RECENT_LIMIT).map((r) => ({ ...r, radiusKm: clampRadius(r.radiusKm) }));
    return { ...parsed.data, radiusKm: clampRadius(parsed.data.radiusKm), recent };
  } catch {
    return EMPTY_STATE;
  }
}

export function saveLocationState(storage: Pick<Storage, 'setItem'>, state: LocationState): void {
  try {
    storage.setItem(STORAGE_KEY, JSON.stringify(state));
  } catch {
    // Storage full or blocked: the choice still works for this visit.
  }
}

/** Great-circle distance in km (spherical model; enough to compare nearby picks). */
export function distanceKm(a: { lat: number; lng: number }, b: { lat: number; lng: number }): number {
  const rad = Math.PI / 180;
  const dLat = (b.lat - a.lat) * rad;
  const dLng = (b.lng - a.lng) * rad;
  const h = Math.sin(dLat / 2) ** 2 + Math.cos(a.lat * rad) * Math.cos(b.lat * rad) * Math.sin(dLng / 2) ** 2;
  return 2 * 6371 * Math.asin(Math.min(1, Math.sqrt(h)));
}

/** Puts a pick first in the recent list, replacing the same place, and keeps at most five. */
export function addRecent(recent: readonly RecentPlace[], place: RecentPlace): RecentPlace[] {
  const others = recent.filter((r) => distanceKm(r, place) >= SAME_PLACE_KM);
  return [place, ...others].slice(0, RECENT_LIMIT);
}
