import type { CampaignSummary } from '../api/types';

export type CollectingInput = Pick<CampaignSummary, 'status' | 'deadline' | 'participantCount' | 'maxParticipants'>;

/** Still taking people: OPEN or THRESHOLD_REACHED, before the deadline, with free places. */
export function isCollecting(campaign: CollectingInput, now: Date): boolean {
  return (
    (campaign.status === 'OPEN' || campaign.status === 'THRESHOLD_REACHED') &&
    now.getTime() < new Date(campaign.deadline).getTime() &&
    campaign.participantCount < campaign.maxParticipants
  );
}
