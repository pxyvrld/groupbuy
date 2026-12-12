import { LogOut } from 'lucide-react';
import { useEffect, useRef, type ReactNode } from 'react';
import { Link, useSearchParams } from 'react-router';

import { useLogout } from '../../auth/useLogout';
import { useMyCampaigns, useMyParticipations, useMySavings } from '../../api/campaigns';
import type { CampaignSummary, Savings } from '../../api/types';
import { messageFor } from '../../i18n/errors';
import { formatPrice, plural } from '../../lib/format';
import { savingsCampaigns } from '../../lib/savings';
import { CAMPAIGN_STATUS } from '../../lib/status';
import { SINGLE_COLUMN_QUERY, useMediaQuery } from '../../lib/useMediaQuery';
import { Badge } from '../../ui/Badge';
import { buttonClass } from '../../ui/button';
import { Illustration } from '../../ui/Illustration';
import { Notice } from '../../ui/Notice';
import { tabClass, tabCountClass, tabsClass } from '../../ui/tabs';
import styles from './DashboardPage.module.css';
import { OrganizerPanel } from './OrganizerPanel';
import { ParticipationsList } from './ParticipationsList';

type Tab = 'participating' | 'organizing';

function people(n: number) {
  return `${n} ${plural(n, 'osoba', 'osoby', 'osób')}`;
}

function CampaignItem({
  campaign,
  selected,
  onSelect,
  children,
}: {
  campaign: CampaignSummary;
  selected: boolean;
  onSelect: () => void;
  /** The panel opened under the item in the one-column layout. */
  children?: ReactNode;
}) {
  const status = CAMPAIGN_STATUS[campaign.status];
  const editable = campaign.status === 'OPEN' && campaign.participantCount === 0;
  return (
    <li className={styles.itemRow}>
      <button type="button" className={styles.item} aria-pressed={selected} onClick={onSelect}>
        <span className={styles.itemTitle}>{campaign.title}</span>
        <span className={styles.itemMeta}>
          <Badge tone={status.tone}>{status.label}</Badge>
          <span className={styles.muted}>
            {people(campaign.participantCount)} ·{' '}
            {editable ? 'możesz edytować' : formatPrice(campaign.currentUnitPrice)}
          </span>
        </span>
      </button>
      {children}
    </li>
  );
}

/** "Twoja oszczędność: 128 zł w 4 zakończonych kampaniach" (D38); nothing while nothing was saved. */
function SavingsLine({ savings }: { savings: Savings | undefined }) {
  const where = savings && savingsCampaigns(savings);
  if (!savings || !where) {
    return null;
  }
  return (
    <p className={styles.savings}>
      Twoja oszczędność: <strong className="num">{formatPrice(savings.totalSaved)}</strong> {where}
    </p>
  );
}

/** "Moje kampanie" (UC09, FR16, FR17; mockup desktop-my-campaigns). */
export function DashboardPage() {
  const [params, setParams] = useSearchParams();
  const tab: Tab = params.get('tab') === 'organizing' ? 'organizing' : 'participating';
  const participations = useMyParticipations();
  const campaigns = useMyCampaigns();
  const savings = useMySavings();
  const logout = useLogout();
  // In one column the panel opens under its campaign, so the list stays within reach.
  const singleColumn = useMediaQuery(SINGLE_COLUMN_QUERY);
  const itemsRef = useRef<HTMLUListElement>(null);
  const revealSelected = useRef(false);

  const participationItems = participations.data?.pages.flatMap((p) => p.content) ?? [];
  const campaignItems = campaigns.data?.pages.flatMap((p) => p.content) ?? [];
  const participationCount = participations.data?.pages[0]?.totalElements;
  const campaignCount = campaigns.data?.pages[0]?.totalElements;

  const selectedId = params.get('campaign');
  const selected = campaignItems.find((c) => c.id === selectedId) ?? campaignItems[0];

  useEffect(() => {
    // The panel of the previous campaign closes above the chosen one, which may move it off screen.
    if (!revealSelected.current) return;
    revealSelected.current = false;
    itemsRef.current?.querySelector('[aria-pressed="true"]')?.parentElement?.scrollIntoView({ block: 'start' });
  }, [selected?.id]);

  const setTab = (next: Tab) => {
    setParams(next === 'organizing' ? { tab: next } : {}, { replace: true });
  };

  const select = (id: string) => {
    revealSelected.current = singleColumn;
    setParams({ tab: 'organizing', campaign: id }, { replace: true });
  };

  const count = (n: number | undefined) =>
    n === undefined ? null : (
      <span className={tabCountClass}>
        <span className="visually-hidden">: </span>
        {n}
      </span>
    );
  const query = tab === 'participating' ? participations : campaigns;

  return (
    <div className={styles.page}>
      <div className={styles.heading}>
        <h1 className={styles.title}>Moje kampanie</h1>
        <SavingsLine savings={savings.data} />
      </div>

      <div className={tabsClass()} role="tablist" aria-label="Moje kampanie">
        <button
          type="button"
          role="tab"
          id="tab-participating"
          aria-controls="panel-participating"
          aria-selected={tab === 'participating'}
          className={tabClass}
          onClick={() => setTab('participating')}
        >
          Biorę udział{count(participationCount)}
        </button>
        <button
          type="button"
          role="tab"
          id="tab-organizing"
          aria-controls="panel-organizing"
          aria-selected={tab === 'organizing'}
          className={tabClass}
          onClick={() => setTab('organizing')}
        >
          Organizuję{count(campaignCount)}
        </button>
      </div>

      <div role="tabpanel" id={`panel-${tab}`} aria-labelledby={`tab-${tab}`} className={styles.tabPanel}>
        {query.isError && !query.data ? (
          <Notice
            role="alert"
            title="Nie udało się wczytać kampanii"
            actions={
              <button type="button" className={buttonClass('primary')} onClick={() => void query.refetch()}>
                Spróbuj ponownie
              </button>
            }
          >
            <p>{messageFor(query.error)}</p>
          </Notice>
        ) : query.isPending ? (
          <p className={styles.muted}>Wczytuję…</p>
        ) : tab === 'participating' ? (
          participationItems.length === 0 ? (
            <Notice
              illustration={<Illustration kind="participations" />}
              title="Nie bierzesz jeszcze udziału w żadnej kampanii"
              actions={
                <Link to="/campaigns" className={buttonClass('primary')}>
                  Szukaj kampanii w okolicy
                </Link>
              }
            >
              <p>Znajdź kampanię w okolicy i dołącz. Płacisz dopiero przy odbiorze.</p>
            </Notice>
          ) : (
            <ParticipationsList items={participationItems} />
          )
        ) : campaignItems.length === 0 ? (
          <Notice
            illustration={<Illustration kind="organizing" />}
            title="Nie organizujesz jeszcze kampanii"
            actions={
              <Link to="/create" className={buttonClass('accent')}>
                Utwórz kampanię
              </Link>
            }
          >
            <p>Załóż kampanię, a sąsiedzi dołączą. Tu zobaczysz uczestników i oznaczysz odbiór.</p>
          </Notice>
        ) : (
          <div className={styles.organizing}>
            <ul ref={itemsRef} className={styles.items} aria-label="Twoje kampanie">
              {campaignItems.map((c) => (
                <CampaignItem key={c.id} campaign={c} selected={c.id === selected?.id} onSelect={() => select(c.id)}>
                  {singleColumn && c.id === selected?.id && <OrganizerPanel key={c.id} campaign={c} />}
                </CampaignItem>
              ))}
            </ul>
            {!singleColumn && (
              <div className={styles.panelArea}>
                {selected && <OrganizerPanel key={selected.id} campaign={selected} />}
              </div>
            )}
          </div>
        )}

        {query.hasNextPage && (
          <button
            type="button"
            className={buttonClass('secondary', { className: styles.more })}
            onClick={() => void query.fetchNextPage()}
            disabled={query.isFetchingNextPage}
          >
            {query.isFetchingNextPage ? 'Wczytuję…' : 'Pokaż więcej'}
          </button>
        )}
      </div>

      <button
        type="button"
        className={buttonClass('secondary', { block: true, className: styles.logout })}
        onClick={logout}
      >
        <LogOut size={18} aria-hidden="true" />
        Wyloguj się
      </button>
    </div>
  );
}
