/** Search radius limits (D27): 0.5–50 km, slider step 0.5 km, quick options 1, 5, 20 km. */
export const RADIUS_MIN = 0.5;
export const RADIUS_MAX = 50;
export const RADIUS_STEP = 0.5;
export const RADIUS_DEFAULT = 5;
export const RADIUS_PRESETS = [1, 5, 20] as const;

/** Clamps to 0.5–50 km and rounds to the 0.5 km step; anything unreadable gives the default. */
export function clampRadius(value: number): number {
  if (!Number.isFinite(value)) {
    return RADIUS_DEFAULT;
  }
  const stepped = Math.round(value / RADIUS_STEP) * RADIUS_STEP;
  return Math.min(RADIUS_MAX, Math.max(RADIUS_MIN, stepped));
}

/** Radius from a URL parameter; missing or invalid gives the default. */
export function parseRadius(raw: string | null): number {
  if (raw === null || raw.trim() === '') {
    return RADIUS_DEFAULT;
  }
  return clampRadius(Number(raw.replace(',', '.')));
}
