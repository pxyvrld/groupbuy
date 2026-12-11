import { useState } from 'react';
import { Link } from 'react-router';

import { useCampaign, useMarkPickedUp, useParticipants } from '../../api/campaigns';
import type { CampaignSummary } from '../../api/types';
import { messageFor } from '../../i18n/errors';
import { formatPickupTime, formatPrice, formatShortDateTime } from '../../lib/format';
import { PARTICIPATION_STATUS } from '../../lib/status';
import { Badge } from '../../ui/Badge';
import { buttonClass } from '../../ui/button';
import { InlineMessage } from '../../ui/Notice';
import { OrganizerActions } from '../campaign/OrganizerActions';
import { PriceTag } from '../../ui/PriceTag';
import styles from './DashboardPage.module.css';

const CANCELLABLE = ['OPEN', 'THRESHOLD_REACHED', 'CLOSED'];

/**
 * The organizer's panel of one campaign (UC14, UC15, UC17; mockup desktop-my-campaigns): numbers,
 * participants with pickups, and the actions on the campaign.
 */
export function OrganizerPanel({ campaign }: { campaign: CampaignSummary }) {
  const details = useCampaign(campaign.id);
  const participants = useParticipants(campaign.id);
  const markPickedUp = useMarkPickedUp();
  const [error, setError] = useState<string | null>(null);

  const rows = participants.data ?? [];
  const pickedUp = rows.filter((p) => p.status === 'PICKED_UP').length;
  const closed = campaign.status === 'CLOSED';
  const finalPrice = closed || campaign.status === 'COMPLETED';

  const mark = (participationId: string) => {
    setError(null);
    markPickedUp.mutate({ campaignId: campaign.id, participationId }, { onError: (e) => setError(messageFor(e)) });
  };

  return (
    <section className={styles.panel} aria-labelledby="panel-title">
      <div className={styles.panelHead}>
        <div className={styles.panelTitleBox}>
          <h2 id="panel-title" className={styles.panelTitle}>
            <Link to={`/campaign/${campaign.id}`} className={styles.itemLink}>
              {campaign.title}
            </Link>
          </h2>
          <p className={styles.muted}>
            Odbiór: {formatPickupTime(campaign.pickupTime)} · {campaign.pickup.address}
          </p>
        </div>
        <div className={styles.panelActions}>
          <OrganizerActions
            campaignId={campaign.id}
            title={campaign.title}
            participantCount={campaign.participantCount}
            canEdit={details.data?.isEditable ?? false}
            canCancel={CANCELLABLE.includes(campaign.status)}
            canComplete={closed}
          />
        </div>
      </div>

      <dl className={styles.stats}>
        <div className={styles.stat}>
          <dt>Uczestnicy</dt>
          <dd className="num">
            {campaign.participantCount}
            <span className={styles.statOf}>/{campaign.maxParticipants}</span>
          </dd>
        </div>
        <div className={styles.stat}>
          <dt>Odebrało</dt>
          <dd className="num">
            {participants.isPending ? (
              '…'
            ) : (
              <>
                {pickedUp}
                <span className={styles.statOf}>/{rows.length}</span>
              </>
            )}
          </dd>
        </div>
        <div className={styles.stat}>
          <dt>{finalPrice ? 'Cena końcowa' : 'Cena teraz'}</dt>
          <dd>
            <PriceTag size="md">{formatPrice(campaign.currentUnitPrice)}</PriceTag>
          </dd>
        </div>
      </dl>

      {error && <InlineMessage tone="error">{error}</InlineMessage>}

      {participants.isError ? (
        <InlineMessage tone="error">
          <span>{messageFor(participants.error)}</span>
          <button
            type="button"
            className={buttonClass('secondary', { size: 'small' })}
            onClick={() => void participants.refetch()}
          >
            Spróbuj ponownie
          </button>
        </InlineMessage>
      ) : participants.isPending ? (
        <p className={styles.muted}>Wczytuję uczestników…</p>
      ) : rows.length === 0 ? (
        <p className={styles.empty}>
          {campaign.status === 'OPEN' ? 'Nikt jeszcze nie dołączył.' : 'Nikt nie wziął udziału w tej kampanii.'}
        </p>
      ) : (
        <table className={styles.table}>
          <thead>
            <tr>
              <th scope="col">Uczestnik</th>
              <th scope="col">Dołączył(a)</th>
              <th scope="col">Status</th>
              <th scope="col">
                <span className="visually-hidden">Odbiór</span>
              </th>
            </tr>
          </thead>
          <tbody>
            {rows.map((p) => {
              const status = PARTICIPATION_STATUS[p.status];
              const pending = markPickedUp.isPending && markPickedUp.variables?.participationId === p.participationId;
              return (
                <tr key={p.participationId}>
                  <th scope="row">{p.displayName}</th>
                  <td className={styles.muted}>{formatShortDateTime(p.joinedAt)}</td>
                  <td>
                    <Badge tone={status.tone}>{status.label}</Badge>
                  </td>
                  <td className={styles.rowAction}>
                    {closed && p.status === 'ACTIVE' && (
                      <button
                        type="button"
                        className={buttonClass('outline', { size: 'small' })}
                        onClick={() => mark(p.participationId)}
                        disabled={markPickedUp.isPending}
                        aria-label={`Oznacz odbiór: ${p.displayName}`}
                      >
                        {pending ? 'Zapisywanie…' : 'Oznacz odbiór'}
                      </button>
                    )}
                  </td>
                </tr>
              );
            })}
          </tbody>
        </table>
      )}

      <p className={styles.footnote}>
        {closed
          ? 'Kampanię możesz zakończyć, nawet jeśli nie wszyscy odebrali zamówienie.'
          : campaign.status === 'OPEN' || campaign.status === 'THRESHOLD_REACHED'
            ? 'Odbiór oznaczysz po zakończeniu zbiórki.'
            : campaign.status === 'COMPLETED'
              ? 'Kampania zrealizowana.'
              : 'Kampania anulowana.'}
      </p>
    </section>
  );
}
