import { UserPlus } from 'lucide-react';
import { useState } from 'react';

import type { CampaignSummary } from '../../api/types';
import { inviteText, shareInvite, type ShareResult } from '../../lib/invite';
import { buttonClass, type ButtonVariant } from '../../ui/button';
import { InlineMessage } from '../../ui/Notice';
import styles from './ActionPanel.module.css';

type InviteCampaign = Pick<
  CampaignSummary,
  'id' | 'title' | 'participantCount' | 'minParticipants' | 'currentUnitPrice' | 'nextTier'
>;

/**
 * "Zaproś sąsiada" (D37): the system share sheet with a ready message about what is missing, or
 * the message and the link copied. Nothing is sent without the press of the button.
 */
export function InviteButton({ campaign, variant = 'secondary' }: { campaign: InviteCampaign; variant?: ButtonVariant }) {
  const [result, setResult] = useState<ShareResult | null>(null);
  const [busy, setBusy] = useState(false);
  const text = inviteText(campaign);
  const url = `${window.location.origin}/campaign/${campaign.id}`;

  const onInvite = async () => {
    setBusy(true);
    setResult(null);
    setResult(await shareInvite({ title: campaign.title, text, url }, navigator));
    setBusy(false);
  };

  return (
    <>
      <button type="button" className={buttonClass(variant, { block: true })} onClick={() => void onInvite()} disabled={busy}>
        <UserPlus size={18} aria-hidden="true" />
        Zaproś sąsiada
      </button>
      {result === 'copied' && <InlineMessage tone="success">Link skopiowany. Wyślij go sąsiadowi.</InlineMessage>}
      {result === 'failed' && (
        <InlineMessage tone="info">
          <label className={styles.copyLabel}>
            Skopiuj i wyślij sąsiadowi:
            <input
              className={styles.copyField}
              readOnly
              value={`${text} ${url}`}
              onFocus={(e) => e.currentTarget.select()}
            />
          </label>
        </InlineMessage>
      )}
    </>
  );
}
