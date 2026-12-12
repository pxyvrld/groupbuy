import type { Savings } from '../api/types';
import { formatPrice } from './format';

/** What one unit costs less than the base price, in whole grosze; 0 when nothing is saved or a price is unknown. */
export function unitSaving(basePrice: number, currentUnitPrice: number): number {
  const cents = Math.round(basePrice * 100) - Math.round(currentUnitPrice * 100);
  return cents > 0 ? cents / 100 : 0;
}

/** "Razem taniej o 14 zł" (D37), or `null` while the base price applies. */
export function savingText(basePrice: number, currentUnitPrice: number): string | null {
  const saving = unitSaving(basePrice, currentUnitPrice);
  return saving > 0 ? `Razem taniej o ${formatPrice(saving)}` : null;
}

/** "w 4 zakończonych kampaniach" for the savings counter (D38), or `null` when nothing was saved. */
export function savingsCampaigns(savings: Savings): string | null {
  if (!(savings.totalSaved > 0)) {
    return null;
  }
  const n = savings.campaignsCount;
  return n === 1 ? 'w 1 zakończonej kampanii' : `w ${n} zakończonych kampaniach`;
}
