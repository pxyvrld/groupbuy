import { TrendingDown } from 'lucide-react';
import type { CSSProperties } from 'react';

import type { CampaignDetails } from '../../api/types';
import { formatPrice, plural } from '../../lib/format';
import {
  axisTicks,
  currentStep,
  filledShare,
  priceSteps,
  stepHeight,
  xPercent,
  type PriceStep,
} from '../../lib/priceSteps';
import { nextTierMessage, tierChips } from '../../lib/tiers';
import { Amount } from '../../ui/PriceTag';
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

function persons(n: number): string {
  return `${n} ${plural(n, 'osoba', 'osoby', 'osób')}`;
}

/** The people a step covers, for screen readers: "od 1 do 5 osób", "od 12 do 24 osób". */
function stepRange(step: PriceStep, last: boolean): string {
  const from = Math.max(1, step.from);
  const to = last ? step.to : step.to - 1;
  return to > from ? `od ${from} do ${to} osób` : persons(from);
}

const pct = (value: number) => `${value}%`;

/**
 * How the price falls (UC06, FR07, FR10): steps as wide as their range of participants and as
 * tall as their price. The part already reached is filled, a line marks how many joined and a
 * dashed one the minimum without which the collection is cancelled. The drawing is hidden from
 * screen readers; the list under it says the same in words.
 */
function PriceStepsChart({ campaign }: { campaign: CampaignDetails }) {
  const { participantCount: count, minParticipants: min, maxParticipants: max } = campaign;
  const steps = priceSteps(campaign.basePrice, campaign.priceTiers, max);
  const current = currentStep(steps, count);
  const ticks = axisTicks(steps, max);
  const x = (n: number) => xPercent(n, max);

  return (
    <>
      <div className={styles.chart} aria-hidden="true">
        <div className={styles.lane}>
          <span className={`${styles.nowLabel} num`} style={{ '--x': pct(x(count)) } as CSSProperties}>
            {persons(count)}
          </span>
        </div>

        <div className={styles.plot}>
          {steps.map((step, i) => {
            const filled = filledShare(step, count);
            // The current price stands next to the line of how many joined, on the side with more room.
            const side = i !== current ? undefined : filled > 0.5 ? 'before' : 'after';
            return (
              <div
                key={step.from}
                className={styles.step}
                data-current={i === current || undefined}
                data-reached={count >= step.from || undefined}
                data-label={side}
                style={
                  {
                    left: pct(x(step.from)),
                    width: pct(x(step.to) - x(step.from)),
                    height: pct(stepHeight(step.price, steps)),
                    '--filled': pct(filled * 100),
                  } as CSSProperties
                }
              >
                <span className={`${styles.stepPrice} num`}>
                  <Amount text={formatPrice(step.price)} />
                </span>
              </div>
            );
          })}
          <span className={styles.minLine} style={{ '--x': pct(x(min)) } as CSSProperties} />
          <span className={styles.nowLine} style={{ '--x': pct(x(count)) } as CSSProperties} />
        </div>

        <div className={styles.axis}>
          {ticks.map((n) => (
            <span key={n} className={`${styles.tick} num`} style={{ '--x': pct(x(n)) } as CSSProperties}>
              {n === 0 ? 1 : n}
            </span>
          ))}
          {!ticks.includes(min) && (
            <span className={`${styles.tick} ${styles.minTick} num`} style={{ '--x': pct(x(min)) } as CSSProperties}>
              {min}
            </span>
          )}
        </div>
      </div>

      <ol className="visually-hidden">
        {steps.map((step, i) => (
          <li key={step.from}>
            {stepRange(step, i === steps.length - 1)}: {formatPrice(step.price)} za sztukę
            {i === current && ' (obecna cena)'}
          </li>
        ))}
      </ol>
    </>
  );
}

/**
 * Price tiers with the current one marked, how the price falls with every person who joins, and
 * how many people the next price needs (UC06, FR07, FR10; mockup desktop-campaign-details).
 */
export function PriceTiers({ campaign }: { campaign: CampaignDetails }) {
  const { participantCount: count, minParticipants: min, maxParticipants: max } = campaign;
  const chips = tierChips(campaign.basePrice, campaign.priceTiers, count);
  const missing = min - count;
  const active = campaign.status === 'OPEN' || campaign.status === 'THRESHOLD_REACHED';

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
            <span className={`${styles.range} num`}>{people(closedRange(chip.range, max))}</span>
            <span className={`${styles.price} num`}>
              <Amount text={formatPrice(chip.price)} />
            </span>
          </li>
        ))}
      </ol>

      <section className={styles.steps} aria-labelledby="steps-title">
        <h3 id="steps-title" className={styles.stepsTitle}>
          Jak spada cena
        </h3>

        <PriceStepsChart campaign={campaign} />

        <div className={styles.legend}>
          <p>
            <strong className="num">
              {count} z {max}
            </strong>{' '}
            miejsc zajętych
          </p>
          <p className={styles.legendMin}>
            <span className={styles.minSwatch} aria-hidden="true" />
            <span>
              minimum <span className="num">{persons(min)}</span>
            </span>
          </p>
        </div>

        {active && (
          <p className={styles.next}>
            <TrendingDown size={18} aria-hidden="true" />
            <span>
              {missing > 0 && (
                <>
                  Do minimum brakuje {missing} {plural(missing, 'osoby', 'osób', 'osób')}: bez niego zbiórka zostanie
                  anulowana po terminie.{' '}
                </>
              )}
              {campaign.nextTier
                ? `${nextTierMessage(campaign.nextTier)} dla wszystkich.`
                : 'Najniższa cena osiągnięta.'}
            </span>
          </p>
        )}
      </section>
    </section>
  );
}
