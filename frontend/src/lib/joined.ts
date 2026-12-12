import type { PriceTier } from './tiers';
import { formatPrice, plural } from './format';
import { nextTierFor, nextTierMessage, unitPriceFor } from './tiers';

export interface JoinedInput {
  /** From the join response: counted with the campaign row locked (D05), so it is the caller's place. */
  participantCount: number;
  minParticipants: number;
  basePrice: number;
  priceTiers: readonly PriceTier[];
}

/** What the panel says right after joining (D37): the caller's place and what comes next. */
export function joinedMessage(input: JoinedInput): { title: string; detail: string } {
  const n = input.participantCount;
  const title = n === 1 ? 'Jesteś pierwszą osobą w tej kampanii' : `Jesteś ${n}. osobą w tej kampanii`;
  const toMinimum = input.minParticipants - n;
  const next = nextTierFor(input.priceTiers, n);
  const price = formatPrice(unitPriceFor(input.basePrice, input.priceTiers, n));

  // As in the invitation: the minimum first, unless the next tier is at the minimum.
  if (toMinimum > 0 && next?.minParticipants !== input.minParticipants) {
    return {
      title,
      detail: `Do minimum brakuje ${toMinimum} ${plural(toMinimum, 'osoby', 'osób', 'osób')}. Jeśli tylu się nie zbierze do końca zbiórki, zakup się nie odbędzie i nic nie płacisz.`,
    };
  }
  if (next) {
    return { title, detail: `Cena teraz: ${price}. ${nextTierMessage(next)} dla wszystkich.` };
  }
  return { title, detail: `Masz najniższą cenę w tej kampanii: ${price}.` };
}
