import type { CampaignDetails, CampaignStatus, ParticipationStatus } from '../../api/types';

/** What the details page offers the caller next to the price (UC07, UC08, D25). */
export type CampaignAction =
  /** Cancelled by the organizer or after the deadline without the minimum (D32). */
  | { kind: 'cancelled'; participation: ParticipationStatus | null }
  | {
      kind: 'organizer';
      /** OPEN without participants (D16), from `isEditable`. */
      canEdit: boolean;
      canCancel: boolean;
      /** CLOSED: pickups can be marked and the campaign completed (D17). */
      canComplete: boolean;
      /** The collection is over: CLOSED, COMPLETED, or the deadline passed before the scheduler closed it. */
      ended: boolean;
    }
  /** No more joining or resigning: CLOSED, COMPLETED, or the deadline has passed (D18). */
  | { kind: 'ended'; completed: boolean; participation: ParticipationStatus | null }
  | { kind: 'participating' }
  | { kind: 'full' }
  /** A guest is sent to log in first and comes back here. */
  | { kind: 'join'; requiresLogin: boolean };

type ActionInput = Pick<
  CampaignDetails,
  | 'status'
  | 'deadline'
  | 'participantCount'
  | 'maxParticipants'
  | 'myParticipationStatus'
  | 'isOrganizer'
  | 'isEditable'
>;

const CANCELLABLE: readonly CampaignStatus[] = ['OPEN', 'THRESHOLD_REACHED', 'CLOSED'];

/** The deadline has passed when now is equal to it or later (docs/api.md). */
export function deadlinePassed(deadline: string, now: Date): boolean {
  return now.getTime() >= new Date(deadline).getTime();
}

/**
 * Chooses the action from the campaign state and the caller's context. The checks follow the
 * backend's order (state of the campaign, deadline, participation, places), so the button never
 * offers what the server would refuse with 409.
 */
export function pickAction(campaign: ActionInput, { loggedIn, now }: { loggedIn: boolean; now: Date }): CampaignAction {
  const { status, myParticipationStatus: participation } = campaign;
  const ended = status === 'CLOSED' || status === 'COMPLETED' || deadlinePassed(campaign.deadline, now);

  if (status === 'CANCELLED') {
    return { kind: 'cancelled', participation };
  }
  if (campaign.isOrganizer) {
    return {
      kind: 'organizer',
      canEdit: campaign.isEditable,
      canCancel: CANCELLABLE.includes(status),
      canComplete: status === 'CLOSED',
      ended,
    };
  }
  if (ended) {
    return { kind: 'ended', completed: status === 'COMPLETED', participation };
  }
  if (participation === 'ACTIVE') {
    return { kind: 'participating' };
  }
  if (campaign.participantCount >= campaign.maxParticipants) {
    return { kind: 'full' };
  }
  return { kind: 'join', requiresLogin: !loggedIn };
}
