import { ChevronLeft } from 'lucide-react';
import { useState } from 'react';
import { Link, useParams } from 'react-router';

import { useCampaign } from '../../api/campaigns';
import { ApiError } from '../../api/client';
import type { CampaignDetails } from '../../api/types';
import { messageFor } from '../../i18n/errors';
import { CATEGORY_LABELS } from '../../lib/categories';
import { endsWithinDay, formatDeadline, formatDistance, formatPickupTime, formatPrice, formatTimeLeft } from '../../lib/format';
import { initials } from '../../lib/initials';
import { savingText } from '../../lib/savings';
import { useNow } from '../../lib/useDebounced';
import { useLocationChoice } from '../../location/LocationContext';
import { distanceKm } from '../../location/storage';
import { Badge, PaymentBadge } from '../../ui/Badge';
import { buttonClass } from '../../ui/button';
import { Illustration } from '../../ui/Illustration';
import { Notice } from '../../ui/Notice';
import { PriceTag } from '../../ui/PriceTag';
import { ActionPanel } from './ActionPanel';
import { deadlinePassed } from './actions';
import styles from './CampaignDetailsPage.module.css';
import { PickupMiniMap } from './PickupMiniMap';
import { PriceTiers } from './PriceTiers';

/**
 * The full version of the product photo in a fixed frame (D39). It is the largest element at the
 * top of the page, so it loads at once with high priority instead of lazily. Without a photo (or
 * when it fails to load) the page starts with the title.
 */
function Hero({ campaign }: { campaign: CampaignDetails }) {
  const [broken, setBroken] = useState(false);
  if (!campaign.image || broken) {
    return null;
  }
  return (
    <div className={styles.hero}>
      <img
        src={campaign.image.url}
        alt={campaign.title}
        fetchPriority="high"
        decoding="async"
        className={styles.heroImage}
        onError={() => setBroken(true)}
      />
    </div>
  );
}

function StatusBadges({ campaign, now }: { campaign: CampaignDetails; now: Date }) {
  const active =
    (campaign.status === 'OPEN' || campaign.status === 'THRESHOLD_REACHED') && !deadlinePassed(campaign.deadline, now);
  return (
    <div className={styles.badges}>
      <Badge tone="neutral">{CATEGORY_LABELS[campaign.category]}</Badge>
      {campaign.status === 'CANCELLED' && <Badge tone="danger">Anulowana</Badge>}
      {campaign.status === 'CLOSED' && <Badge tone="status">Zbiórka zamknięta, czas na odbiór</Badge>}
      {campaign.status === 'COMPLETED' && <Badge tone="success">Zrealizowana</Badge>}
      {active && campaign.participantCount >= campaign.minParticipants && (
        <Badge tone="success">Próg minimalny osiągnięty</Badge>
      )}
      {active && (
        <Badge tone={endsWithinDay(campaign.deadline, now) ? 'danger' : 'status'}>
          <span>
            Do końca <span className="num">{formatTimeLeft(campaign.deadline, now)}</span>
          </span>
        </Badge>
      )}
    </div>
  );
}

/** Campaign details (UC06–UC08; mockup desktop-campaign-details). */
export function CampaignDetailsPage() {
  const { id } = useParams();
  const query = useCampaign(id);
  const { place } = useLocationChoice();
  const now = useNow();

  if (query.isPending) {
    return (
      <div className={styles.page} aria-busy="true">
        <p className="visually-hidden">Wczytuję kampanię…</p>
        <div className={styles.skeletonHero} />
      </div>
    );
  }

  if (query.isError) {
    const notFound = query.error instanceof ApiError && query.error.code === 'NOT_FOUND';
    return (
      <div className={styles.page}>
        <Notice
          role="alert"
          illustration={notFound ? <Illustration kind="notFound" /> : undefined}
          title={notFound ? 'Nie ma takiej kampanii' : 'Nie udało się wczytać kampanii'}
          actions={
            <>
              {!notFound && (
                <button type="button" className={buttonClass('primary')} onClick={() => void query.refetch()}>
                  Spróbuj ponownie
                </button>
              )}
              <Link to="/campaigns" className={buttonClass(notFound ? 'primary' : 'link')}>
                Wróć do mapy
              </Link>
            </>
          }
        >
          <p>{notFound ? 'Mogła zostać usunięta albo adres jest niepełny.' : messageFor(query.error)}</p>
        </Notice>
      </div>
    );
  }

  const campaign = query.data;
  const distance = place ? distanceKm(place, campaign.pickup) : null;
  const cheaper = campaign.currentUnitPrice < campaign.basePrice;
  const saving = savingText(campaign.basePrice, campaign.currentUnitPrice);
  const ended = deadlinePassed(campaign.deadline, now) || !['OPEN', 'THRESHOLD_REACHED'].includes(campaign.status);

  return (
    <article className={styles.page}>
      <Link to="/campaigns" className={styles.back}>
        <ChevronLeft size={16} aria-hidden="true" />
        Wróć do mapy
      </Link>

      <div className={styles.layout}>
        <div className={styles.main}>
          <div className={styles.heroArea}>
            <Hero campaign={campaign} />
          </div>

          <header className={styles.intro}>
            <StatusBadges campaign={campaign} now={now} />
            <h1 className={styles.title}>{campaign.title}</h1>
            <p className={styles.byline}>
              Organizator: <strong>{campaign.organizer.displayName}</strong>
              {distance !== null && (
                <>
                  {' · '}
                  <span className="num">{formatDistance(distance)}</span> od Ciebie
                </>
              )}
            </p>
            {campaign.description && <p className={styles.description}>{campaign.description}</p>}
          </header>

          <div className={styles.tiersArea}>
            <PriceTiers campaign={campaign} />
          </div>
        </div>

        <aside className={styles.side}>
          <section className={`${styles.box} ${styles.priceBox}`} aria-label="Cena i udział">
            <p className={styles.priceLabel}>
              {campaign.status === 'CLOSED' || campaign.status === 'COMPLETED' ? 'Cena końcowa' : 'Twoja cena teraz'}
            </p>
            <p className={styles.price}>
              <PriceTag size="lg" unit="/szt.">
                {formatPrice(campaign.currentUnitPrice)}
              </PriceTag>
              {cheaper && (
                <s className={`${styles.basePrice} num`}>
                  <span className="visually-hidden">Cena bazowa: </span>
                  {formatPrice(campaign.basePrice)}
                </s>
              )}
            </p>
            {saving && <p className={`${styles.saving} num`}>{saving}</p>}
            <p className={styles.deadline}>
              {ended ? 'Zbiórka zakończyła się' : 'Zbiórka kończy się'} w{' '}
              <span className="num">{formatDeadline(campaign.deadline)}</span>
            </p>
            <ActionPanel campaign={campaign} now={now} />
          </section>

          <section className={`${styles.box} ${styles.pickupBox}`} aria-labelledby="pickup-title">
            <PickupMiniMap
              key={`${campaign.pickup.lat},${campaign.pickup.lng}`}
              pickup={campaign.pickup}
              className={styles.miniMap}
            />
            <div className={styles.pickupBody}>
              <h2 id="pickup-title" className={styles.boxTitle}>
                Punkt odbioru
              </h2>
              <p>{campaign.pickup.address}</p>
              <p className={`${styles.muted} num`}>{formatPickupTime(campaign.pickupTime)}</p>
              <p>
                <PaymentBadge long />
              </p>
            </div>
          </section>

          <section className={`${styles.box} ${styles.organizerBox}`} aria-label="Organizator">
            <span className={styles.avatar} aria-hidden="true">
              {initials(campaign.organizer.displayName)}
            </span>
            <div>
              <p className={styles.organizerName}>{campaign.organizer.displayName}</p>
              <p className={styles.muted}>Organizator kampanii</p>
            </div>
          </section>
        </aside>
      </div>
    </article>
  );
}
