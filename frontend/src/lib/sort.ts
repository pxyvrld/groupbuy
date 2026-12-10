import type { SortKey } from '../api/types';

/** Sort orders of the radius search (D14). */
export const SORT_LABELS: Record<SortKey, string> = {
  distance: 'Najbliżej',
  deadline: 'Kończące się wkrótce',
  newest: 'Najnowsze',
};

export function readSort(raw: string | null): SortKey {
  return raw !== null && Object.hasOwn(SORT_LABELS, raw) ? (raw as SortKey) : 'distance';
}
