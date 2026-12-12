import type { CampaignSummary } from '../api/types';
import { isCollecting } from './collecting';
import { endsWithinDay } from './format';

/** At most one badge on a card, from real data only (D37). */
export type CampaignBadge = 'almost' | 'lastDay' | 'new';

export const BADGE_LABELS: Record<CampaignBadge, string> = {
  almost: 'Prawie próg',
  lastDay: 'Ostatnia doba',
  new: 'Nowa',
};

type BadgeInput = Pick<
  CampaignSummary,
  'status' | 'deadline' | 'createdAt' | 'participantCount' | 'minParticipants' | 'maxParticipants' | 'nextTier'
>;

const DAY = 24 * 60 * 60 * 1000;

/** People still needed for the next thing that changes: the minimum while it is not reached, then the next tier. */
export function peopleToNextGoal(campaign: BadgeInput): number | null {
  const toMinimum = campaign.minParticipants - campaign.participantCount;
  if (toMinimum > 0) {
    return toMinimum;
  }
  return campaign.nextTier?.participantsNeeded ?? null;
}

/**
 * The badge of a campaign that is still collecting, in order of importance: "Prawie próg" (1–2
 * people to the minimum or the next tier: what one more person changes), "Ostatnia doba" (less
 * than 24 h to the deadline; the time left is on every card anyway), "Nowa" (created less than
 * 24 h ago; says nothing about the price).
 */
export function campaignBadge(campaign: BadgeInput, now: Date): CampaignBadge | null {
  if (!isCollecting(campaign, now)) {
    return null;
  }
  const needed = peopleToNextGoal(campaign);
  if (needed !== null && needed >= 1 && needed <= 2) {
    return 'almost';
  }
  if (endsWithinDay(campaign.deadline, now)) {
    return 'lastDay';
  }
  // A campaign created a moment "in the future" (clock skew) is new as well.
  if (now.getTime() - new Date(campaign.createdAt).getTime() < DAY) {
    return 'new';
  }
  return null;
}
