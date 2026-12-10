import { z } from 'zod';

import { CATEGORIES, type Category } from '../../lib/categories';

/**
 * The campaign form (UC10–UC12). Inputs stay text, so "42,00" and a half-typed number keep what
 * the user wrote; `toRequest` converts the checked values. The rules mirror the backend
 * (`CampaignRequest`, `CampaignRequestValidator`, docs/api.md), with one message per field in the
 * same order of checks, so the form rarely sends what the server would refuse.
 */

export const MAX_TIERS = 10;

export interface TierValues {
  minParticipants: string;
  unitPrice: string;
}

export interface CampaignFormValues {
  title: string;
  description: string;
  category: Category | '';
  imageUrl: string;
  basePrice: string;
  minParticipants: string;
  maxParticipants: string;
  /** Tiers after the base price (the base price row is shown, not edited, in the tier list). */
  priceTiers: TierValues[];
  pickup: { lat: number | null; lng: number | null; address: string };
  /** `datetime-local` values in the user's time zone. */
  deadline: string;
  pickupTime: string;
}

const MONEY = /^\d{1,8}(?:[.,]\d{1,2})?$/;
const INTEGER = /^\d{1,9}$/;

/** "42,50" → 42.5; `null` when it is not an amount with at most 8 digits and 2 decimal places. */
export function parseMoney(text: string): number | null {
  const trimmed = text.trim();
  return MONEY.test(trimmed) ? Number(trimmed.replace(',', '.')) : null;
}

export function parseCount(text: string): number | null {
  const trimmed = text.trim();
  return INTEGER.test(trimmed) ? Number(trimmed) : null;
}

/** A `datetime-local` value as a date, `null` when empty or invalid. */
export function parseLocal(text: string): Date | null {
  if (!text) return null;
  const date = new Date(text);
  return Number.isNaN(date.getTime()) ? null : date;
}

const twoDecimals = new Intl.NumberFormat('pl-PL', { minimumFractionDigits: 2, maximumFractionDigits: 2 });

/** 36 → "36,00 zł", as in the messages of the mockup. */
export const formatAmount = (value: number) => `${twoDecimals.format(value)} zł`;

/** 36 → "36,00": the value an input gets when the form is filled from a campaign. */
export const moneyInput = (value: number) => twoDecimals.format(value).replace(/\s/g, '');

function moneyIssue(text: string, empty: string): string | null {
  if (!text.trim()) return empty;
  const value = parseMoney(text);
  if (value === null) return 'Podaj kwotę, np. 42,00: najwyżej 8 cyfr przed przecinkiem i 2 po nim.';
  if (value <= 0) return 'Kwota musi być większa od zera.';
  return null;
}

function countIssue(text: string, empty: string): string | null {
  if (!text.trim()) return empty;
  const value = parseCount(text);
  if (value === null) return 'Podaj liczbę całkowitą.';
  if (value < 1) return 'Podaj co najmniej 1.';
  return null;
}

/** Builds the schema; `now` is injected so the deadline check can be tested. */
export function campaignFormSchema(now: () => Date = () => new Date()) {
  return z
    .object({
      title: z
        .string()
        .refine((t) => t.trim().length > 0, 'Podaj nazwę produktu.')
        .refine((t) => t.length <= 150, 'Nazwa może mieć najwyżej 150 znaków.'),
      description: z.string().max(5000, 'Opis może mieć najwyżej 5000 znaków.'),
      category: z.union([z.enum(CATEGORIES), z.literal('')]).refine((c) => c !== '', 'Wybierz kategorię.'),
      imageUrl: z
        .string()
        .max(500, 'Adres może mieć najwyżej 500 znaków.')
        .refine((u) => {
          const url = u.trim();
          if (!url) return true;
          if (!/^https?:\/\//i.test(url)) return false;
          try {
            new URL(url);
            return true;
          } catch {
            return false;
          }
        }, 'Podaj adres zdjęcia zaczynający się od http:// albo https://.'),
      basePrice: z.string(),
      minParticipants: z.string(),
      maxParticipants: z.string(),
      priceTiers: z
        .array(z.object({ minParticipants: z.string(), unitPrice: z.string() }))
        .min(1, 'Dodaj co najmniej jeden próg z niższą ceną.')
        .max(MAX_TIERS, `Kampania może mieć najwyżej ${MAX_TIERS} progów.`),
      pickup: z.object({
        lat: z.number().min(-90).max(90).nullable(),
        lng: z.number().min(-180).max(180).nullable(),
        address: z
          .string()
          .refine((a) => a.trim().length > 0, 'Podaj adres punktu odbioru.')
          .refine((a) => a.length <= 255, 'Adres może mieć najwyżej 255 znaków.'),
      }),
      deadline: z.string(),
      pickupTime: z.string(),
    })
    .superRefine((values, ctx) => {
      const issue = (path: (string | number)[], message: string) => ctx.addIssue({ code: 'custom', path, message });

      const baseIssue = moneyIssue(values.basePrice, 'Podaj cenę bazową.');
      if (baseIssue) issue(['basePrice'], baseIssue);
      const minIssue = countIssue(values.minParticipants, 'Podaj minimalną liczbę uczestników.');
      if (minIssue) issue(['minParticipants'], minIssue);
      const maxIssue = countIssue(values.maxParticipants, 'Podaj limit miejsc.');
      if (maxIssue) issue(['maxParticipants'], maxIssue);

      const base = baseIssue ? null : parseMoney(values.basePrice);
      const min = minIssue ? null : parseCount(values.minParticipants);
      const max = maxIssue ? null : parseCount(values.maxParticipants);
      if (min !== null && max !== null && max < min) {
        issue(['maxParticipants'], 'Limit miejsc nie może być mniejszy niż minimum uczestników.');
      }

      // Tiers: as the backend, an "ascending"/"descending" error wins over the limit of that field.
      let previous: { count: number | null; price: number | null } | null = null;
      for (const [i, tier] of values.priceTiers.entries()) {
        const countError = countIssue(tier.minParticipants, 'Podaj liczbę osób.');
        const count = countError ? null : parseCount(tier.minParticipants);
        if (countError) {
          issue(['priceTiers', i, 'minParticipants'], countError);
        } else if (previous?.count != null && count! <= previous.count) {
          issue(['priceTiers', i, 'minParticipants'], `Próg musi być większy niż poprzedni (${previous.count}).`);
        } else if (max !== null && count! > max) {
          issue(['priceTiers', i, 'minParticipants'], `Próg nie może przekraczać limitu miejsc (${max}).`);
        }

        const priceError = moneyIssue(tier.unitPrice, 'Podaj cenę za sztukę.');
        const price = priceError ? null : parseMoney(tier.unitPrice);
        if (priceError) {
          issue(['priceTiers', i, 'unitPrice'], priceError);
        } else if (previous?.price != null && price! >= previous.price) {
          issue(
            ['priceTiers', i, 'unitPrice'],
            `Cena w kolejnym progu musi być niższa niż w poprzednim (${formatAmount(previous.price)}).`,
          );
        } else if (base !== null && price! >= base) {
          issue(['priceTiers', i, 'unitPrice'], `Cena progu musi być niższa niż cena bazowa (${formatAmount(base)}).`);
        }
        previous = { count, price };
      }

      if (values.pickup.lat === null || values.pickup.lng === null) {
        issue(['pickup', 'lat'], 'Kliknij na mapie, gdzie będzie punkt odbioru.');
      }

      const deadline = parseLocal(values.deadline);
      if (!deadline) {
        issue(['deadline'], 'Podaj termin zakończenia zbiórki.');
      } else if (deadline.getTime() <= now().getTime()) {
        issue(['deadline'], 'Termin zbiórki musi być w przyszłości.');
      }
      const pickupTime = parseLocal(values.pickupTime);
      if (!pickupTime) {
        issue(['pickupTime'], 'Podaj termin odbioru.');
      } else if (deadline && pickupTime.getTime() <= deadline.getTime()) {
        issue(['pickupTime'], 'Odbiór musi być później niż koniec zbiórki.');
      }
    });
}

/** Fields of each step, for checking a step before the next one (and for finding the step of a server error). */
export const STEP_FIELDS = [
  ['title', 'category', 'description', 'imageUrl'],
  ['basePrice', 'minParticipants', 'maxParticipants', 'priceTiers'],
  ['pickup', 'deadline', 'pickupTime'],
] as const;

/** The step (0-based) holding a field path such as `priceTiers.1.unitPrice`; the summary for anything else. */
export function stepOfField(path: string): number {
  const root = path.split('.')[0];
  const index = STEP_FIELDS.findIndex((fields) => (fields as readonly string[]).includes(root ?? ''));
  return index === -1 ? STEP_FIELDS.length : index;
}
