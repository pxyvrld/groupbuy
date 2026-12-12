import type { CampaignSummary } from '../api/types';
import { formatPrice, plural } from './format';

export { isCollecting as canInvite } from './collecting';

type InviteInput = Pick<
  CampaignSummary,
  'title' | 'participantCount' | 'minParticipants' | 'currentUnitPrice' | 'nextTier'
>;

const TITLE_MAX = 40;

/**
 * The title in quotes, cut at a word to about 40 characters. A cut title does not end on a word
 * of one or two letters ("z", "w", "1"), which would read as part of the next one.
 */
export function quotedTitle(title: string): string {
  const clean = title.trim().replace(/\s+/gu, ' ');
  if (clean.length <= TITLE_MAX) {
    return `„${clean}”`;
  }
  const words = clean.slice(0, TITLE_MAX + 1).split(' ');
  if (words.length > 1) {
    words.pop(); // the word cut in the middle, or empty after a space
  }
  while (words.length > 1 && words[words.length - 1]!.replace(/[,.;:–-]+$/u, '').length < 3) {
    words.pop();
  }
  const short = words.join(' ').slice(0, TITLE_MAX).replace(/[\s,.;:–-]+$/u, '');
  return `„${short}…”`;
}

const people = (n: number) => `${n} ${plural(n, 'osoby', 'osób', 'osób')}`;

/**
 * The message sent with the link, from the campaign as it is now (D37): what is missing to the
 * minimum, or to the next price, or the lowest price already reached.
 */
export function inviteText(campaign: InviteInput): string {
  const title = quotedTitle(campaign.title);
  const toMinimum = campaign.minParticipants - campaign.participantCount;
  const next = campaign.nextTier;
  // Below the minimum the purchase may not happen at all, so that comes first, unless the next tier
  // is at the minimum and its price says both.
  if (toMinimum > 0 && next?.minParticipants !== campaign.minParticipants) {
    return `Brakuje ${people(toMinimum)}, żeby zakup ${title} doszedł do skutku. Dołączysz?`;
  }
  if (next) {
    return `Brakuje ${people(next.participantsNeeded)} do ceny ${formatPrice(next.unitPrice)} za ${title}, dołączysz?`;
  }
  return `Kupujemy razem ${title} po ${formatPrice(campaign.currentUnitPrice)}. Dołączysz?`;
}

export interface InviteData {
  title: string;
  text: string;
  url: string;
}

/** The part of `navigator` the invitation uses, so tests can pass their own. */
export interface ShareTarget {
  share?: (data: InviteData) => Promise<void>;
  canShare?: (data: InviteData) => boolean;
  clipboard?: { writeText: (text: string) => Promise<void> };
}

export type ShareResult = 'shared' | 'cancelled' | 'copied' | 'failed';

const isAbort = (error: unknown) => error instanceof Error && error.name === 'AbortError';

/**
 * Shares through the system sheet (Web Share API) where there is one; closing the sheet is not an
 * error. Without it, or when sharing fails, the text and the link go to the clipboard.
 */
export async function shareInvite(data: InviteData, target: ShareTarget): Promise<ShareResult> {
  if (typeof target.share === 'function' && target.canShare?.(data) !== false) {
    try {
      await target.share(data);
      return 'shared';
    } catch (error) {
      if (isAbort(error)) {
        return 'cancelled';
      }
    }
  }
  try {
    if (!target.clipboard) {
      return 'failed';
    }
    await target.clipboard.writeText(`${data.text} ${data.url}`);
    return 'copied';
  } catch {
    return 'failed';
  }
}
