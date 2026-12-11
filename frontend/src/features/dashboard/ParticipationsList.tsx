import { Link } from 'react-router';

import type { Participation } from '../../api/types';
import { formatPickupTime, formatPrice } from '../../lib/format';
import { CAMPAIGN_STATUS, PARTICIPATION_STATUS } from '../../lib/status';
import { Badge } from '../../ui/Badge';
import { PriceTag } from '../../ui/PriceTag';
import styles from './DashboardPage.module.css';

/** What the participation means now, in one sentence (D32: a cancelled campaign keeps the participation). */
function participationNote(p: Participation): string {
  if (p.campaignStatus === 'CANCELLED') {
    return p.status === 'CANCELLED'
      ? 'Zrezygnowano, a potem kampania została anulowana.'
      : 'Kampania anulowana. Nic nie płacisz.';
  }
  if (p.status === 'CANCELLED') {
    return 'Zrezygnowano z udziału.';
  }
  if (p.status === 'PICKED_UP') {
    return 'Zamówienie odebrane.';
  }
  if (p.campaignStatus === 'CLOSED') {
    return `Zbiórka zamknięta. Odbiór: ${formatPickupTime(p.pickupTime)}, ${p.pickup.address}.`;
  }
  if (p.campaignStatus === 'COMPLETED') {
    return 'Kampania zrealizowana.';
  }
  return `Odbiór: ${formatPickupTime(p.pickupTime)}, ${p.pickup.address}. Płacisz przy odbiorze.`;
}

/**
 * "Biorę udział" (UC09): every participation, newest first, also cancelled ones. On a wide screen
 * each row spreads over the width: the campaign, what happens next, the price.
 */
export function ParticipationsList({ items }: { items: Participation[] }) {
  return (
    <ul className={styles.participations}>
      {items.map((p) => {
        const status = PARTICIPATION_STATUS[p.status];
        const campaign = CAMPAIGN_STATUS[p.campaignStatus];
        const showCampaign = p.campaignStatus !== 'OPEN' && p.campaignStatus !== 'THRESHOLD_REACHED';
        return (
          <li
            key={p.id}
            className={styles.participation}
            data-inactive={p.status === 'CANCELLED' || p.campaignStatus === 'CANCELLED' || undefined}
          >
            <div className={styles.participationMain}>
              <h2 className={styles.itemTitle}>
                <Link to={`/campaign/${p.campaignId}`} className={styles.itemLink}>
                  {p.campaignTitle}
                </Link>
              </h2>
              <div className={styles.badges}>
                <Badge tone={status.tone}>{status.label}</Badge>
                {showCampaign && <Badge tone={campaign.tone}>{campaign.label}</Badge>}
              </div>
            </div>
            <p className={styles.participationNote}>{participationNote(p)}</p>
            <div className={styles.participationPrice}>
              <PriceTag>{formatPrice(p.currentUnitPrice)}</PriceTag>
              <span className={`${styles.muted} num`}>
                {p.participantCount} / {p.maxParticipants} osób
              </span>
            </div>
          </li>
        );
      })}
    </ul>
  );
}
