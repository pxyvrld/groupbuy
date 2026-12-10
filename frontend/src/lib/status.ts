import type { CampaignStatus, ParticipationStatus } from '../api/types';
import type { BadgeTone } from '../ui/Badge';

/** Campaign states for people (diagram 05), with the tone of their badge. */
export const CAMPAIGN_STATUS: Record<CampaignStatus, { label: string; tone: BadgeTone }> = {
  OPEN: { label: 'Otwarta', tone: 'neutral' },
  THRESHOLD_REACHED: { label: 'Próg osiągnięty', tone: 'highlight' },
  CLOSED: { label: 'Zbiórka zamknięta', tone: 'highlight' },
  COMPLETED: { label: 'Zrealizowana', tone: 'success' },
  CANCELLED: { label: 'Anulowana', tone: 'danger' },
};

export const PARTICIPATION_STATUS: Record<ParticipationStatus, { label: string; tone: BadgeTone }> = {
  ACTIVE: { label: 'Aktywne', tone: 'highlight' },
  PICKED_UP: { label: 'Odebrane', tone: 'success' },
  CANCELLED: { label: 'Zrezygnowano', tone: 'muted' },
};
