import type { CampaignDetails, CampaignRequest, CampaignSummary } from '../../api/types';
import type { Category } from '../../lib/categories';
import type { NextTier, PriceTier } from '../../lib/tiers';
import { moneyInput, parseCount, parseLocal, parseMoney, type CampaignFormValues } from './schema';

const pad = (n: number) => String(n).padStart(2, '0');

/** A date as a `datetime-local` value in the user's time zone: "2026-12-17T20:00". */
export function toLocalInput(date: Date): string {
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}T${pad(date.getHours())}:${pad(date.getMinutes())}`;
}

/** A new form: the collection ends in a week at 20:00, pickup two days later at 10:00. */
export function emptyForm(now: Date = new Date()): CampaignFormValues {
  const deadline = new Date(now);
  deadline.setDate(deadline.getDate() + 7);
  deadline.setHours(20, 0, 0, 0);
  const pickup = new Date(deadline);
  pickup.setDate(pickup.getDate() + 2);
  pickup.setHours(10, 0, 0, 0);
  return {
    title: '',
    description: '',
    category: '',
    image: null,
    basePrice: '',
    minParticipants: '',
    maxParticipants: '',
    priceTiers: [{ minParticipants: '', unitPrice: '' }],
    pickup: { lat: null, lng: null, address: '' },
    deadline: toLocalInput(deadline),
    pickupTime: toLocalInput(pickup),
  };
}

/** The form filled from a campaign being edited (UC12). */
export function formFromDetails(details: CampaignDetails): CampaignFormValues {
  return {
    title: details.title,
    description: details.description ?? '',
    category: details.category,
    image: details.image,
    basePrice: moneyInput(details.basePrice),
    minParticipants: String(details.minParticipants),
    maxParticipants: String(details.maxParticipants),
    priceTiers: details.priceTiers.map((t) => ({
      minParticipants: String(t.minParticipants),
      unitPrice: moneyInput(t.unitPrice),
    })),
    pickup: { ...details.pickup },
    deadline: toLocalInput(new Date(details.deadline)),
    pickupTime: toLocalInput(new Date(details.pickupTime)),
  };
}

/** The request body from checked values; `version` only when editing (D05). */
export function toRequest(values: CampaignFormValues, version?: number): CampaignRequest {
  const description = values.description.trim();
  return {
    title: values.title.trim(),
    description: description || null,
    category: values.category as Category,
    imageId: values.image?.imageId ?? null,
    basePrice: parseMoney(values.basePrice)!,
    minParticipants: parseCount(values.minParticipants)!,
    maxParticipants: parseCount(values.maxParticipants)!,
    priceTiers: values.priceTiers.map((t) => ({
      minParticipants: parseCount(t.minParticipants)!,
      unitPrice: parseMoney(t.unitPrice)!,
    })),
    deadline: parseLocal(values.deadline)!.toISOString(),
    pickupTime: parseLocal(values.pickupTime)!.toISOString(),
    pickup: { lat: values.pickup.lat!, lng: values.pickup.lng!, address: values.pickup.address.trim() },
    ...(version === undefined ? {} : { version }),
  };
}

/**
 * The campaign as the card will show it to others, from whatever is filled in so far: a new
 * campaign has no participants, so the base price applies. Prices not filled in yet are `NaN`,
 * which the card shows as "?". `localPreview` is the chosen photo before the server has it.
 */
export function previewSummary(
  values: CampaignFormValues,
  now: Date = new Date(),
  localPreview: string | null = null,
): CampaignSummary {
  const basePrice = parseMoney(values.basePrice) ?? Number.NaN;
  const tiers: PriceTier[] = values.priceTiers
    .map((t) => ({ minParticipants: parseCount(t.minParticipants), unitPrice: parseMoney(t.unitPrice) ?? Number.NaN }))
    .filter((t): t is PriceTier => t.minParticipants !== null && t.minParticipants > 0);
  const first = [...tiers].sort((a, b) => a.minParticipants - b.minParticipants)[0];
  const nextTier: NextTier | null =
    first && Number.isFinite(first.unitPrice) ? { ...first, participantsNeeded: first.minParticipants } : null;
  const deadline = parseLocal(values.deadline) ?? now;
  const pickupTime = parseLocal(values.pickupTime) ?? now;

  return {
    id: 'preview',
    title: values.title.trim(),
    category: values.category || 'OTHER',
    // A photo still being sent is shown from the user's own file.
    image: localPreview ? { imageId: 'preview', url: localPreview, thumbnailUrl: localPreview } : values.image,
    basePrice,
    currentUnitPrice: basePrice,
    priceTiers: tiers,
    nextTier,
    participantCount: 0,
    minParticipants: parseCount(values.minParticipants) ?? 0,
    maxParticipants: parseCount(values.maxParticipants) ?? 0,
    deadline: deadline.toISOString(),
    pickupTime: pickupTime.toISOString(),
    pickup: { lat: values.pickup.lat ?? 0, lng: values.pickup.lng ?? 0, address: values.pickup.address.trim() },
    distanceKm: null,
    status: 'OPEN',
    createdAt: now.toISOString(),
  };
}
