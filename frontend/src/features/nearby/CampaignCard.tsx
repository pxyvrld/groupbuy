import { Clock } from 'lucide-react';
import { useState, type Ref } from 'react';
import { Link } from 'react-router';

import type { CampaignSummary } from '../../api/types';
import { BADGE_LABELS, campaignBadge, type CampaignBadge } from '../../lib/badges';
import { CATEGORY_ICONS, CATEGORY_LABELS } from '../../lib/categories';
import { endsWithinDay, formatDistance, formatPrice, formatTimeLeft } from '../../lib/format';
import { savingText } from '../../lib/savings';
import { nextTierMessage, nextTierShort, tierChips } from '../../lib/tiers';
import { Badge, PaymentBadge, type BadgeTone } from '../../ui/Badge';
import { PriceTag } from '../../ui/PriceTag';
import styles from './CampaignCard.module.css';

const BADGE_TONES: Record<CampaignBadge, BadgeTone> = { almost: 'success', lastDay: 'danger', new: 'status' };

/** The current price on its tag, and under it what buying together takes off the base price (D37). */
function Price({
  campaign,
  unit,
  preview = false,
  withSaving = true,
}: {
  campaign: CampaignSummary;
  unit?: string;
  preview?: boolean;
  withSaving?: boolean;
}) {
  const saving = withSaving ? savingText(campaign.basePrice, campaign.currentUnitPrice) : null;
  return (
    <p className={styles.price}>
      <span className="visually-hidden">Cena teraz: </span>
      <PriceTag unit={unit}>{preview ? priceOrUnknown(campaign.currentUnitPrice) : formatPrice(campaign.currentUnitPrice)}</PriceTag>
      {saving && <span className={`${styles.saving} num`}>{saving}</span>}
    </p>
  );
}

/** A price, or "?" while the campaign form has no valid value for it (preview). */
const priceOrUnknown = (value: number) => (Number.isFinite(value) && value > 0 ? formatPrice(value) : '?');

/** The photo's thumbnail in a fixed square (D39); without a photo, the category icon. */
function Thumbnail({ campaign, compact }: { campaign: CampaignSummary; compact: boolean }) {
  const [broken, setBroken] = useState(false);
  const Icon = CATEGORY_ICONS[campaign.category];

  return (
    <div className={styles.thumb}>
      {campaign.image && !broken ? (
        <img
          src={campaign.image.thumbnailUrl}
          alt={campaign.title}
          loading="lazy"
          decoding="async"
          className={styles.image}
          onError={() => setBroken(true)}
        />
      ) : (
        <>
          <Icon size={compact ? 22 : 24} aria-hidden="true" className={styles.thumbIcon} />
          <span className="visually-hidden">{CATEGORY_LABELS[campaign.category]}</span>
        </>
      )}
    </div>
  );
}

function Progress({ campaign }: { campaign: CampaignSummary }) {
  const { participantCount: count, maxParticipants: max } = campaign;
  const percent = max > 0 ? Math.min(100, (count / max) * 100) : 0;
  return (
    <div
      className={styles.bar}
      role="progressbar"
      aria-valuemin={0}
      aria-valuemax={max}
      aria-valuenow={count}
      aria-valuetext={`${count} z ${max} osób`}
    >
      <div className={styles.barFill} style={{ width: `${percent}%` }} />
    </div>
  );
}

/**
 * Pickup address and distance. On a narrow card only the address is shortened: the distance is
 * what people compare, so it always stays whole.
 */
function Meta({ address, distanceKm }: { address: string; distanceKm: number | null }) {
  return (
    <p className={styles.meta}>
      <span className={styles.address}>{address}</span>
      {distanceKm !== null && (
        <span className={`${styles.distance} num`}>
          {address && <span aria-hidden="true"> · </span>}
          {formatDistance(distanceKm)}
        </span>
      )}
    </p>
  );
}

interface Props {
  campaign: CampaignSummary;
  selected?: boolean;
  /** Selects the campaign, so its pin is highlighted on the map. Without it the card is not selectable. */
  onSelect?: (id: string) => void;
  onHover?: (id: string | null) => void;
  now: Date;
  ref?: Ref<HTMLElement>;
  /**
   * Preview in the campaign form ("Tak zobaczą to inni"): not a link, values not filled in yet
   * shown as "?", and the payment note the participants will see in the details.
   */
  preview?: boolean;
}

/** Campaign on the list (mockup desktop-main): tiers, participants, time left and the price. */
export function CampaignCard({ campaign, selected = false, onSelect, onHover, now, ref, preview = false }: Props) {
  const chips = tierChips(campaign.basePrice, campaign.priceTiers, campaign.participantCount);
  const badge = campaignBadge(campaign, now);

  return (
    <article
      ref={ref}
      className={styles.card}
      data-selected={selected || undefined}
      data-link={(!onSelect && !preview) || undefined}
      onMouseEnter={() => onHover?.(campaign.id)}
      onMouseLeave={() => onHover?.(null)}
    >
      {onSelect && !preview && (
        <button
          type="button"
          className={styles.selectArea}
          aria-pressed={selected}
          aria-label={`Pokaż na mapie: ${campaign.title}`}
          onClick={() => onSelect(campaign.id)}
        />
      )}
      <Thumbnail campaign={campaign} compact={false} />

      <div className={styles.body}>
        {badge && (
          <p className={styles.badge}>
            <Badge tone={BADGE_TONES[badge]}>{BADGE_LABELS[badge]}</Badge>
          </p>
        )}
        <div className={styles.titleRow}>
          <h3 className={styles.title}>
            {preview ? (
              campaign.title || 'Nazwa produktu'
            ) : (
              <Link to={`/campaign/${campaign.id}`} className={styles.titleLink}>
                {campaign.title}
              </Link>
            )}
          </h3>
          <Price campaign={campaign} unit="/szt." preview={preview} />
        </div>

        <Meta
          address={campaign.pickup.address || (preview ? 'Adres punktu odbioru' : '')}
          distanceKm={campaign.distanceKm}
        />

        <div className={styles.progressRow}>
          <Progress campaign={campaign} />
          <span className={`${styles.count} num`}>
            <strong>{campaign.participantCount}</strong> / {campaign.maxParticipants} osób
          </span>
        </div>

        <ul className={styles.tiers} aria-label="Progi cenowe">
          {chips.map((chip) => (
            <li key={chip.range} className={`${styles.tier} num`} data-active={chip.active || undefined}>
              {chip.range} · <strong>{priceOrUnknown(chip.price)}</strong>
              {chip.active && <span className="visually-hidden"> (obecna cena)</span>}
            </li>
          ))}
        </ul>

        <div className={styles.footer}>
          <p className={styles.next}>{nextTierMessage(campaign.nextTier)}</p>
          <p className={styles.time} data-soon={endsWithinDay(campaign.deadline, now) || undefined}>
            <Clock size={14} aria-hidden="true" />
            <span className="visually-hidden">Do końca:</span>
            <span className="num">{formatTimeLeft(campaign.deadline, now)}</span>
          </p>
        </div>
        {preview && (
          <p>
            <PaymentBadge />
          </p>
        )}
      </div>
    </article>
  );
}

function timeLeftPhrase(deadline: string, now: Date): string {
  const left = formatTimeLeft(deadline, now);
  return left === 'zakończona' ? 'zbiórka zakończona' : `koniec za ${left}`;
}

/** Short card in the phone map sheet (mockup mobile-map); the whole card opens the details. */
export function CompactCampaignCard({ campaign, now }: { campaign: CampaignSummary; now: Date }) {
  return (
    <Link to={`/campaign/${campaign.id}`} className={`${styles.card} ${styles.compact}`} data-selected>
      <Thumbnail campaign={campaign} compact />
      <div className={styles.body}>
        <div className={styles.titleRow}>
          <h3 className={styles.title}>{campaign.title}</h3>
          {/* The sheet card has one line for the title: the saving would take it away. */}
          <Price campaign={campaign} withSaving={false} />
        </div>
        <p className={styles.meta}>
          {campaign.distanceKm !== null && (
            <span className={`${styles.distance} num`}>{formatDistance(campaign.distanceKm)} · </span>
          )}
          <span className={styles.address}>{timeLeftPhrase(campaign.deadline, now)}</span>
        </p>
        <div className={styles.progressRow}>
          <Progress campaign={campaign} />
          <span className={`${styles.count} num`}>
            {campaign.participantCount}/{campaign.maxParticipants}
          </span>
        </div>
        <p className={styles.next}>{nextTierShort(campaign.nextTier)}</p>
      </div>
    </Link>
  );
}
