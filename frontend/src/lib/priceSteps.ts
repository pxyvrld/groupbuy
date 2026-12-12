import type { PriceTier } from '../api/types';

/** A price over a range of participants: from `from` (inclusive) up to `to`. */
export interface PriceStep {
  from: number;
  to: number;
  price: number;
}

/**
 * The price over the number of participants: the base price up to the first tier, then each tier
 * up to the next one, the last one up to the place limit. Tiers at or above the limit can never be
 * reached and are left out.
 */
export function priceSteps(basePrice: number, tiers: readonly PriceTier[], maxParticipants: number): PriceStep[] {
  const sorted = tiers
    .filter((t) => t.minParticipants < maxParticipants)
    .sort((a, b) => a.minParticipants - b.minParticipants);
  const steps: PriceStep[] = [];
  const first = sorted[0];
  if (!first || first.minParticipants > 1) {
    steps.push({ from: 0, to: first ? first.minParticipants : maxParticipants, price: basePrice });
  }
  sorted.forEach((tier, i) => {
    steps.push({
      from: tier.minParticipants,
      to: sorted[i + 1]?.minParticipants ?? maxParticipants,
      price: tier.unitPrice,
    });
  });
  return steps;
}

/** Where `n` participants sit on the horizontal axis, in percent of the place limit. */
export function xPercent(n: number, maxParticipants: number): number {
  if (maxParticipants <= 0) return 0;
  return (Math.min(maxParticipants, Math.max(0, n)) / maxParticipants) * 100;
}

/** The lowest step keeps this share of the height, so its price still has room. */
export const MIN_STEP_HEIGHT = 34;

/** Height of a step in percent: linear in the price between the cheapest and the dearest step. */
export function stepHeight(price: number, steps: readonly PriceStep[]): number {
  const prices = steps.map((s) => s.price);
  const top = Math.max(...prices);
  const bottom = Math.min(...prices);
  if (!(top > bottom)) return 100;
  return MIN_STEP_HEIGHT + ((100 - MIN_STEP_HEIGHT) * (price - bottom)) / (top - bottom);
}

/** The step whose price applies now: the last one that `count` participants have reached. */
export function currentStep(steps: readonly PriceStep[], count: number): number {
  return steps.reduce((found, step, i) => (count >= step.from ? i : found), 0);
}

/** How much of a step is already filled with participants, from 0 to 1. */
export function filledShare(step: PriceStep, count: number): number {
  const width = step.to - step.from;
  if (width <= 0) return count >= step.from ? 1 : 0;
  return Math.min(1, Math.max(0, (count - step.from) / width));
}

/** The marks on the axis: where each step starts, and the place limit. */
export function axisTicks(steps: readonly PriceStep[], maxParticipants: number): number[] {
  return [...new Set([...steps.map((s) => s.from), maxParticipants])].sort((a, b) => a - b);
}
