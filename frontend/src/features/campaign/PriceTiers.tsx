import { TrendingUp } from 'lucide-react';

import type { CampaignDetails } from '../../api/types';
import { formatPrice, plural } from '../../lib/format';
import { nextTierMessage, tierChips } from '../../lib/tiers';
import styles from './PriceTiers.module.css';

/** "20+" closed by the place limit: "20–30"; "1–9" stays. */
function closedRange(range: string, max: number): string {
  if (!range.endsWith('+')) return range;
  const from = Number(range.slice(0, -1));
  return from >= max ? `${max}` : `${from}–${max}`;
}

function people(range: string): string {
  const last = Number(range.split('–').pop());
  return `${range} ${plural(last, 'osoba', 'osoby', 'osób')}`;
}

/**
 * Price tiers with the current one marked, the participant bar with the minimum and the tier
 * thresholds, and how many people the next price needs (UC06, FR07, FR10; mockup desktop-campaign-details).
 */
export function PriceTiers({ campaign }: { campaign: CampaignDetails }) {
  const { participantCount: count, minParticipants: min, maxParticipants: max } = campaign;
  const chips = tierChips(campaign.basePrice, campaign.priceTiers, count);
  const percent = (value: number) => `${Math.min(100, (value / max) * 100)}%`;
  const missing = min - count;
  const active = campaign.status === 'OPEN' || campaign.status === 'THRESHOLD_REACHED';
  const thresholds = campaign.priceTiers.map((t) => t.minParticipants).filter((n) => n > 0 && n < max && n !== min);

  return (
    <section className={styles.card} aria-labelledby="tiers-title">
      <div className={styles.header}>
        <h2 id="tiers-title" className={styles.title}>
          Progi cenowe
        </h2>
        <p className={styles.subtitle}>Cena spada dla wszystkich uczestników</p>
      </div>

      <ol className={styles.tiers}>
        {chips.map((chip) => (
          <li key={chip.range} className={styles.tier} data-active={chip.active || undefined}>
            {chip.active && <span className={styles.flag}>Aktualna cena</span>}
            <span className={styles.range}>{people(closedRange(chip.range, max))}</span>
            <span className={styles.price}>{formatPrice(chip.price)}</span>
          </li>
        ))}
      </ol>

      <div className={styles.progress}>
        <div className={styles.progressLabels}>
          <p>
            <strong className={styles.count}>{count}</strong> z {max} miejsc zajętych
          </p>
          <p className={styles.minimum}>
            minimum: {min} {plural(min, 'osoba', 'osoby', 'osób')}
          </p>
        </div>
        <div
          className={styles.bar}
          role="progressbar"
          aria-valuemin={0}
          aria-valuemax={max}
          aria-valuenow={count}
          aria-valuetext={`${count} z ${max} miejsc, minimum ${min}`}
        >
          <div className={styles.fill} style={{ width: percent(count) }} />
          {thresholds.map((n) => (
            <span key={n} className={styles.tick} style={{ left: percent(n) }} aria-hidden="true" />
          ))}
          <span
            className={styles.minTick}
            style={{ left: percent(min) }}
            aria-hidden="true"
            title={`Minimum: ${min}`}
          />
        </div>
      </div>

      {active && (
        <p className={styles.next}>
          <TrendingUp size={20} aria-hidden="true" />
          <span>
            {missing > 0 && (
              <>
                Do minimum brakuje {missing} {plural(missing, 'osoby', 'osób', 'osób')}: bez niego zbiórka zostanie
                anulowana po terminie.{' '}
              </>
            )}
            {campaign.nextTier ? `${nextTierMessage(campaign.nextTier)} dla wszystkich.` : 'Najniższa cena osiągnięta.'}
          </span>
        </p>
      )}
    </section>
  );
}
