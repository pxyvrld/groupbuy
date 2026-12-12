import { CircleCheck, CircleX, Users } from 'lucide-react';
import { useState } from 'react';
import { Link, useLocation, useNavigate } from 'react-router';

import { useToken } from '../../api/auth';
import { useJoin, useLeave } from '../../api/campaigns';
import type { CampaignDetails, Participation } from '../../api/types';
import type { AuthRedirectState } from '../../auth/redirect';
import { messageFor } from '../../i18n/errors';
import { formatPickupTime } from '../../lib/format';
import { canInvite } from '../../lib/invite';
import { buttonClass } from '../../ui/button';
import { InlineMessage } from '../../ui/Notice';
import { pickAction } from './actions';
import styles from './ActionPanel.module.css';
import { InviteButton } from './InviteButton';
import { JoinedPanel } from './JoinedPanel';
import { OrganizerActions } from './OrganizerActions';

type Feedback = { tone: 'success' | 'error'; text: string } | null;

/** The button under the price and what it leads to (UC07, UC08, D25, D32). */
export function ActionPanel({ campaign, now }: { campaign: CampaignDetails; now: Date }) {
  const token = useToken();
  const navigate = useNavigate();
  const location = useLocation();
  const join = useJoin();
  const leave = useLeave();
  const [feedback, setFeedback] = useState<Feedback>(null);
  /** The join response while the panel shows what joining changed. */
  const [joined, setJoined] = useState<Participation | null>(null);

  const action = pickAction(campaign, { loggedIn: token !== null, now });
  const pending = join.isPending || leave.isPending;
  const pickup = `${formatPickupTime(campaign.pickupTime)}, ${campaign.pickup.address}`;
  const invite = canInvite(campaign, now);

  const onJoin = () => {
    if (action.kind === 'join' && action.requiresLogin) {
      const state: AuthRedirectState = { from: location.pathname };
      navigate('/login', { state });
      return;
    }
    setFeedback(null);
    join.mutate(campaign.id, {
      onSuccess: (participation) => setJoined(participation),
      onError: (error) => setFeedback({ tone: 'error', text: messageFor(error) }),
    });
  };

  const onLeave = () => {
    setFeedback(null);
    setJoined(null);
    leave.mutate(campaign.id, {
      onSuccess: () =>
        setFeedback({ tone: 'success', text: 'Zrezygnowano z udziału. Możesz dołączyć ponownie do końca zbiórki.' }),
      onError: (error) => setFeedback({ tone: 'error', text: messageFor(error) }),
    });
  };

  // Until the details refresh, the action may still be "join": the response already says otherwise.
  if (joined && (action.kind === 'join' || action.kind === 'participating')) {
    return (
      <div className={styles.panel}>
        <JoinedPanel campaign={campaign} participation={joined} now={now} onDone={() => setJoined(null)} />
      </div>
    );
  }

  return (
    <div className={styles.panel}>
      {action.kind === 'join' && (
        <>
          <button
            type="button"
            className={buttonClass('accent', { size: 'large', block: true })}
            onClick={onJoin}
            disabled={pending}
          >
            {join.isPending ? 'Dołączanie…' : 'Dołącz do kampanii'}
          </button>
          <p className={styles.note}>
            {action.requiresLogin && 'Zaloguj się, żeby dołączyć. '}
            Możesz zrezygnować do zakończenia zbiórki. Płacisz dopiero przy odbiorze.
          </p>
        </>
      )}

      {action.kind === 'participating' && (
        <>
          <p className={styles.state} data-tone="success">
            <CircleCheck size={18} aria-hidden="true" />
            Bierzesz udział
          </p>
          {invite && <InviteButton campaign={campaign} />}
          <button type="button" className={buttonClass('danger', { block: true })} onClick={onLeave} disabled={pending}>
            {leave.isPending ? 'Rezygnowanie…' : 'Zrezygnuj'}
          </button>
          <p className={styles.note}>Odbiór: {pickup}. Płacisz organizatorowi przy odbiorze.</p>
        </>
      )}

      {action.kind === 'full' && (
        <>
          <button type="button" className={buttonClass('accent', { size: 'large', block: true })} disabled>
            Brak wolnych miejsc
          </button>
          <p className={styles.note}>
            Wszystkie miejsca są zajęte. Ktoś może jeszcze zrezygnować przed końcem zbiórki.
          </p>
        </>
      )}

      {action.kind === 'ended' && (
        <>
          <p className={styles.state}>
            <Users size={18} aria-hidden="true" />
            Zbiórka zakończona
          </p>
          <p className={styles.note}>
            {action.participation === 'PICKED_UP'
              ? 'Zamówienie odebrane.'
              : action.participation === 'ACTIVE'
                ? action.completed
                  ? 'Kampania zrealizowana.'
                  : `Bierzesz udział. Odbiór: ${pickup}. Płacisz przy odbiorze.`
                : action.completed
                  ? 'Kampania zrealizowana.'
                  : 'Nowe osoby nie mogą już dołączyć.'}
          </p>
        </>
      )}

      {action.kind === 'cancelled' && (
        <>
          <p className={styles.state} data-tone="danger">
            <CircleX size={18} aria-hidden="true" />
            Kampania anulowana
          </p>
          <p className={styles.note}>
            {action.participation === 'ACTIVE' || action.participation === 'PICKED_UP'
              ? 'Zbiórka się nie odbędzie. Nic nie płacisz.'
              : 'Zbiórka się nie odbędzie.'}
          </p>
        </>
      )}

      {action.kind === 'organizer' && (
        <>
          <p className={styles.state}>To Twoja kampania</p>
          {invite && <InviteButton campaign={campaign} />}
          <div className={styles.organizer}>
            <OrganizerActions
              campaignId={campaign.id}
              title={campaign.title}
              participantCount={campaign.participantCount}
              canEdit={action.canEdit}
              canCancel={action.canCancel}
              canComplete={action.canComplete}
              block
            />
            <Link to={`/dashboard?tab=organizing&campaign=${campaign.id}`} className={buttonClass('link')}>
              Uczestnicy i odbiór
            </Link>
          </div>
          <p className={styles.note}>
            {action.canEdit
              ? 'Edytować możesz, dopóki nikt nie dołączył.'
              : action.canComplete
                ? 'Zbiórka zakończona. Oznaczaj odbiór na liście uczestników.'
                : action.ended
                  ? 'Zbiórka zakończona.'
                  : 'Ktoś już dołączył, więc kampanii nie można edytować.'}
          </p>
        </>
      )}

      {feedback && <InlineMessage tone={feedback.tone}>{feedback.text}</InlineMessage>}
    </div>
  );
}
