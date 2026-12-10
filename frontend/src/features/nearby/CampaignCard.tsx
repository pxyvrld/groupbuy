import { Clock } from 'lucide-react';
import { useState, type Ref } from 'react';
import { Link } from 'react-router';

import type { CampaignSummary } from '../../api/types';
import { CATEGORY_ICONS, CATEGORY_LABELS } from '../../lib/categories';
import { formatDistance, formatPrice, formatTimeLeft } from '../../lib/format';
import { nextTierMessage, nextTierShort, tierChips } from '../../lib/tiers';
import { PaymentBadge } from '../../ui/Badge';
import styles from './CampaignCard.module.css';

/** A price, or "?" while the campaign form has no valid value for it (preview). */
const priceOrUnknown = (value: number) => (Number.isFinite(value) && value > 0 ? formatPrice(value) : '?');

function Thumbnail({ campaign, compact }: { campaign: CampaignSummary; compact: boolean }) {
  const [broken, setBroken] = useState(false);
  const Icon = CATEGORY_ICONS[campaign.category];

  return (
    <div className={styles.thumb}>
      {campaign.imageUrl && !broken ? (
        <img
          src={campaign.imageUrl}
          alt=""
          loading="lazy"
          referrerPolicy="no-referrer"
          className={styles.image}
          onError={() => setBroken(true)}
        />
      ) : (
        <>
          <Icon size={compact ? 28 : 30} strokeWidth={1.6} aria-hidden="true" className={styles.thumbIcon} />
          {!compact && <span className={styles.thumbLabel}>{CATEGORY_LABELS[campaign.category]}</span>}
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

  return (
    <article
      ref={ref}
      className={styles.card}
      data-selected={selected || undefined}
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
          <span className={styles.badge}>
            <Clock size={15} strokeWidth={2.4} aria-hidden="true" />
            <span className="visually-hidden">Do końca:</span>
            {formatTimeLeft(campaign.deadline, now)}
          </span>
        </div>

        <p className={styles.meta}>
          {campaign.pickup.address || (preview ? 'Adres punktu odbioru' : '')}
          {campaign.distanceKm !== null && <> · {formatDistance(campaign.distanceKm)}</>}
        </p>

        <div className={styles.progressRow}>
          <Progress campaign={campaign} />
          <span className={styles.count}>
            <strong>{campaign.participantCount}</strong> / {campaign.maxParticipants} osób
          </span>
        </div>

        <ul className={styles.tiers} aria-label="Progi cenowe">
          {chips.map((chip) => (
            <li key={chip.range} className={styles.tier} data-active={chip.active || undefined}>
              {chip.range} · <strong>{priceOrUnknown(chip.price)}</strong>
              {chip.active && <span className="visually-hidden"> (obecna cena)</span>}
            </li>
          ))}
        </ul>

        <div className={styles.footer}>
          <p className={styles.next}>{nextTierMessage(campaign.nextTier)}</p>
          <p className={styles.price}>
            <span className={styles.priceValue}>{priceOrUnknown(campaign.currentUnitPrice)}</span>
            <span className={styles.priceUnit}>/szt.</span>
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
        <h3 className={styles.title}>{campaign.title}</h3>
        <p className={styles.meta}>
          {campaign.distanceKm !== null && <>{formatDistance(campaign.distanceKm)} · </>}
          {timeLeftPhrase(campaign.deadline, now)}
        </p>
        <div className={styles.progressRow}>
          <Progress campaign={campaign} />
          <span className={styles.count}>
            {campaign.participantCount}/{campaign.maxParticipants}
          </span>
        </div>
        <div className={styles.footer}>
          <p className={styles.next}>{nextTierShort(campaign.nextTier)}</p>
          <p className={styles.price}>
            <span className={styles.priceValue}>{formatPrice(campaign.currentUnitPrice)}</span>
          </p>
        </div>
      </div>
    </Link>
  );
}
