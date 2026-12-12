import { CircleCheck } from 'lucide-react';
import { useEffect, useRef } from 'react';

import type { CampaignDetails, Participation } from '../../api/types';
import { formatPickupTime } from '../../lib/format';
import { canInvite } from '../../lib/invite';
import { joinedMessage } from '../../lib/joined';
import { nextTierFor } from '../../lib/tiers';
import { buttonClass } from '../../ui/button';
import styles from './ActionPanel.module.css';
import { InviteButton } from './InviteButton';

/**
 * Right after joining (D37): the caller's place among the participants and what is still missing,
 * with the invitation at hand. Built from the join response, so it does not wait for the refresh.
 */
export function JoinedPanel({
  campaign,
  participation,
  now,
  onDone,
}: {
  campaign: CampaignDetails;
  participation: Participation;
  now: Date;
  onDone: () => void;
}) {
  const headingRef = useRef<HTMLHeadingElement>(null);
  const n = participation.participantCount;
  const message = joinedMessage({
    participantCount: n,
    minParticipants: campaign.minParticipants,
    basePrice: campaign.basePrice,
    priceTiers: campaign.priceTiers,
  });
  // The campaign as it is after this join, for the invitation.
  const current = {
    ...campaign,
    participantCount: n,
    currentUnitPrice: participation.currentUnitPrice,
    nextTier: nextTierFor(campaign.priceTiers, n),
  };

  useEffect(() => {
    // The button that was pressed is gone: the news takes the focus.
    headingRef.current?.focus();
  }, []);

  return (
    <div className={styles.joined}>
      <h2 ref={headingRef} tabIndex={-1} className={styles.joinedTitle}>
        <CircleCheck size={22} aria-hidden="true" />
        {message.title}
      </h2>
      <p className={styles.joinedDetail}>{message.detail}</p>
      {canInvite(current, now) && <InviteButton campaign={current} variant="accent" />}
      <p className={styles.note}>
        Odbiór: {formatPickupTime(participation.pickupTime)}, {participation.pickup.address}. Płacisz organizatorowi
        przy odbiorze.
      </p>
      <button type="button" className={buttonClass('link')} onClick={onDone}>
        Gotowe
      </button>
    </div>
  );
}
