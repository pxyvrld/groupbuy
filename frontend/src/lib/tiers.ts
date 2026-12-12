import { formatPrice, plural } from './format';

export interface PriceTier {
  minParticipants: number;
  unitPrice: number;
}

export interface NextTier extends PriceTier {
  participantsNeeded: number;
}

export interface TierChip {
  /** Participant range: "1–9", "10–19", "20+", or one number when the range has one value. */
  range: string;
  price: number;
  /** The price paid now. */
  active: boolean;
}

/**
 * Chips for the price list on a campaign card: the base price up to the first tier, then every
 * tier up to the next one; the last tier is open ("20+"). The chip whose range holds the current
 * participant count is active. Tiers may come in any order.
 */
export function tierChips(basePrice: number, tiers: readonly PriceTier[], participantCount: number): TierChip[] {
  const sorted = [...tiers].sort((a, b) => a.minParticipants - b.minParticipants);
  // Each step: where it starts counting for the active state, and its label.
  const steps: { from: number; labelFrom: number; to: number | null; price: number }[] = [];
  const first = sorted[0];
  if (!first || first.minParticipants > 1) {
    steps.push({ from: 0, labelFrom: 1, to: first ? first.minParticipants - 1 : null, price: basePrice });
  }
  sorted.forEach((tier, i) => {
    const next = sorted[i + 1];
    steps.push({
      from: tier.minParticipants,
      labelFrom: tier.minParticipants,
      to: next ? next.minParticipants - 1 : null,
      price: tier.unitPrice,
    });
  });

  let activeIndex = -1;
  steps.forEach((step, i) => {
    if (participantCount >= step.from) {
      activeIndex = i;
    }
  });

  return steps.map((step, i) => ({
    range:
      step.to === null
        ? `${step.labelFrom}+`
        : step.to === step.labelFrom
          ? `${step.labelFrom}`
          : `${step.labelFrom}–${step.to}`,
    price: step.price,
    active: i === activeIndex,
  }));
}

/**
 * The first tier not reached by `participantCount`, as the API's `nextTier` (D31), or `null` when
 * the last tier is reached. For a count the client knows before the next refresh: right after joining.
 */
export function nextTierFor(tiers: readonly PriceTier[], participantCount: number): NextTier | null {
  const next = [...tiers]
    .filter((t) => t.minParticipants > participantCount)
    .sort((a, b) => a.minParticipants - b.minParticipants)[0];
  return next ? { ...next, participantsNeeded: next.minParticipants - participantCount } : null;
}

/** The price by the tiers reached: the highest tier not above the count, otherwise the base price (D15). */
export function unitPriceFor(basePrice: number, tiers: readonly PriceTier[], participantCount: number): number {
  const reached = tiers.filter((t) => t.minParticipants <= participantCount);
  return reached.length === 0
    ? basePrice
    : reached.reduce((a, b) => (b.minParticipants > a.minParticipants ? b : a)).unitPrice;
}

/** "Jeszcze 6 osób i cena spadnie do 32 zł", or the note that the lowest price is reached. */
export function nextTierMessage(nextTier: NextTier | null): string {
  if (!nextTier) {
    return 'Najniższa cena osiągnięta';
  }
  const n = nextTier.participantsNeeded;
  return `Jeszcze ${n} ${plural(n, 'osoba', 'osoby', 'osób')} i cena spadnie do ${formatPrice(nextTier.unitPrice)}`;
}

/** Short form for the phone card: "−6 osób do 32 zł". */
export function nextTierShort(nextTier: NextTier | null): string {
  if (!nextTier) {
    return 'najniższa cena';
  }
  const n = nextTier.participantsNeeded;
  return `−${n} ${plural(n, 'osoba', 'osoby', 'osób')} do ${formatPrice(nextTier.unitPrice)}`;
}
