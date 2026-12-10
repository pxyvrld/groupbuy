import { Pencil } from 'lucide-react';
import { useState } from 'react';
import { Link } from 'react-router';

import { useCancelCampaign, useCompleteCampaign } from '../../api/campaigns';
import { messageFor } from '../../i18n/errors';
import { buttonClass } from '../../ui/button';
import { ConfirmDialog } from '../../ui/ConfirmDialog';

interface Props {
  campaignId: string;
  title: string;
  participantCount: number;
  canEdit: boolean;
  canCancel: boolean;
  canComplete: boolean;
  /** Stretch the buttons to the width of a narrow column. */
  block?: boolean;
}

/**
 * The organizer's actions on a campaign (UC12, UC13, UC17): edit while nobody joined, cancel,
 * complete a closed campaign. Cancelling and completing cannot be undone, so both ask first.
 */
export function OrganizerActions({
  campaignId,
  title,
  participantCount,
  canEdit,
  canCancel,
  canComplete,
  block = false,
}: Props) {
  const [confirm, setConfirm] = useState<'cancel' | 'complete' | null>(null);
  const cancel = useCancelCampaign();
  const complete = useCompleteCampaign();
  const mutation = confirm === 'complete' ? complete : cancel;

  const close = () => {
    if (mutation.isPending) return;
    setConfirm(null);
    cancel.reset();
    complete.reset();
  };

  const run = () => {
    mutation.mutate(campaignId, { onSuccess: () => setConfirm(null) });
  };

  const people = participantCount === 1 ? '1 osoba' : `${participantCount} osób`;

  return (
    <>
      {canEdit && (
        <Link to={`/campaign/${campaignId}/edit`} className={buttonClass('secondary', { block })}>
          <Pencil size={18} aria-hidden="true" />
          Edytuj
        </Link>
      )}
      {canCancel && (
        <button type="button" className={buttonClass('danger', { block })} onClick={() => setConfirm('cancel')}>
          Anuluj kampanię
        </button>
      )}
      {canComplete && (
        <button type="button" className={buttonClass('accent', { block })} onClick={() => setConfirm('complete')}>
          Zakończ kampanię
        </button>
      )}

      <ConfirmDialog
        open={confirm === 'cancel'}
        onClose={close}
        title="Anulować kampanię?"
        confirmLabel="Anuluj kampanię"
        destructive
        onConfirm={run}
        pending={cancel.isPending}
        error={cancel.isError ? messageFor(cancel.error) : null}
      >
        <p>
          Kampania „{title}” zniknie z mapy i nikt już do niej nie dołączy.
          {participantCount > 0 && ` Uczestnicy (${people}) zobaczą, że została anulowana.`}
        </p>
        <p>Tej operacji nie można cofnąć.</p>
      </ConfirmDialog>

      <ConfirmDialog
        open={confirm === 'complete'}
        onClose={close}
        title="Zakończyć kampanię?"
        confirmLabel="Zakończ kampanię"
        onConfirm={run}
        pending={complete.isPending}
        error={complete.isError ? messageFor(complete.error) : null}
      >
        <p>Kampania „{title}” zostanie oznaczona jako zrealizowana. Odbioru nie oznaczysz już dla nikogo.</p>
        <p>Możesz ją zakończyć, nawet jeśli nie wszyscy odebrali zamówienie.</p>
      </ConfirmDialog>
    </>
  );
}
