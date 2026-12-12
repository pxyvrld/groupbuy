import { MapPin, SlidersHorizontal } from 'lucide-react';
import { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { Link, useSearchParams } from 'react-router';

import { useToken } from '../../api/auth';
import { useNearbyCampaigns, type NearbyParams } from '../../api/campaigns';
import type { SortKey } from '../../api/types';
import { messageFor } from '../../i18n/errors';
import { isCategory } from '../../lib/categories';
import { formatRadius, plural } from '../../lib/format';
import { RADIUS_MAX } from '../../lib/radius';
import { readSort } from '../../lib/sort';
import { useDebounced, useNow } from '../../lib/useDebounced';
import { PHONE_QUERY, usePrefersReducedMotion, useMediaQuery } from '../../lib/useMediaQuery';
import { ApproximateNotice } from '../../location/ApproximateNotice';
import { useLocationChoice } from '../../location/LocationContext';
import { buttonClass } from '../../ui/button';
import { Illustration } from '../../ui/Illustration';
import { LogoMark } from '../../ui/Logo';
import { Notice } from '../../ui/Notice';
import { Sheet } from '../../ui/Sheet';
import { CampaignCard, CompactCampaignCard } from './CampaignCard';
import { Filters, SortSelect } from './Filters';
import { HowItWorks } from './HowItWorks';
import { NearbyMap } from './NearbyMap';
import styles from './NearbyPage.module.css';

type View = 'map' | 'list';

/** "Kampanie w okolicy" (UC04, UC05): radius search with filters, list and map side by side. */
export function NearbyPage() {
  const { place, radiusKm, setRadius, picking, setPicking, choosePoint, openDialog } = useLocationChoice();
  const [searchParams, setSearchParams] = useSearchParams();
  const isPhone = useMediaQuery(PHONE_QUERY);
  const reduceMotion = usePrefersReducedMotion();
  const now = useNow();
  const guest = useToken() === null;

  // Filters live in the URL, so a search can be shared and survives a reload.
  const category = isCategory(searchParams.get('category')) ? (searchParams.get('category') as NearbyParams['category']) : null;
  const sort = readSort(searchParams.get('sort'));
  const [qInput, setQInput] = useState(() => searchParams.get('q') ?? '');
  const q = useDebounced(qInput, 300);
  const queryRadius = useDebounced(radiusKm, 250);

  const updateParam = useCallback(
    (key: string, value: string | null) => {
      setSearchParams(
        (prev) => {
          const next = new URLSearchParams(prev);
          if (value) next.set(key, value);
          else next.delete(key);
          return next;
        },
        { replace: true },
      );
    },
    [setSearchParams],
  );

  useEffect(() => {
    updateParam('q', q.trim() || null);
  }, [q, updateParam]);

  const params: NearbyParams | null = useMemo(
    () => (place ? { lat: place.lat, lng: place.lng, radiusKm: queryRadius, q, category, sort } : null),
    [place, queryRadius, q, category, sort],
  );
  const query = useNearbyCampaigns(params);
  const campaigns = useMemo(() => query.data?.pages.flatMap((p) => p.content) ?? [], [query.data]);
  const total = query.data?.pages[0]?.totalElements ?? 0;

  const [selection, setSelection] = useState<{ id: string; from: 'list' | 'map' } | null>(null);
  const [hoveredId, setHoveredId] = useState<string | null>(null);
  const selected = campaigns.find((c) => c.id === selection?.id) ?? null;
  const selectedId = selected?.id ?? null;

  // In the address, so coming back from a campaign returns to the list rather than the map.
  const chosenView: View = searchParams.get('view') === 'list' ? 'list' : 'map';
  const setView = (next: View) => updateParam('view', next === 'list' ? 'list' : null);
  // Picking a point needs the map on the phone.
  const view: View = picking ? 'map' : chosenView;
  const [filtersOpen, setFiltersOpen] = useState(false);

  // A pin chosen on the map brings its card into view on the list.
  const cardRefs = useRef(new Map<string, HTMLElement>());
  useEffect(() => {
    if (selection?.from === 'map') {
      cardRefs.current.get(selection.id)?.scrollIntoView({ block: 'nearest', behavior: reduceMotion ? 'auto' : 'smooth' });
    }
  }, [selection, reduceMotion]);

  const filtersActive = qInput.trim() !== '' || category !== null || sort !== 'distance';
  const clearFilters = () => {
    setQInput('');
    // Filters only: the chosen view stays.
    setSearchParams(chosenView === 'list' ? { view: 'list' } : new URLSearchParams(), { replace: true });
  };

  const onSort = (s: SortKey) => updateParam('sort', s === 'distance' ? null : s);
  const filters = (withSort: boolean) => (
    <Filters
      withSort={withSort}
      q={qInput}
      onQ={setQInput}
      sort={sort}
      onSort={onSort}
      category={category}
      onCategory={(c) => updateParam('category', c)}
      radiusKm={radiusKm}
      onRadius={setRadius}
    />
  );

  const countText = `${total} ${plural(total, 'kampania', 'kampanie', 'kampanii')}`;

  return (
    <div className={styles.page} data-view={view} data-full-height>
      {/* Phone: location, filters and the map/list switch (mockup mobile-map). */}
      <div className={styles.phoneBar}>
        <div className={styles.phoneBarRow}>
          <Link to="/campaigns" className={styles.phoneHome} aria-label="groupbuy, strona główna">
            <LogoMark size={32} />
          </Link>
          <button type="button" className={styles.phoneLocation} onClick={openDialog}>
            <MapPin size={18} aria-hidden="true" className={styles.phoneLocationIcon} />
            <span className={styles.phoneLocationLabel}>{place ? place.label : 'Wybierz lokalizację'}</span>
            <span className={`${styles.radiusBadge} num`}>{formatRadius(radiusKm)}</span>
          </button>
          <button
            type="button"
            className={styles.filtersButton}
            onClick={() => setFiltersOpen(true)}
            aria-label={filtersActive ? 'Filtry (aktywne)' : 'Filtry'}
          >
            <SlidersHorizontal size={18} aria-hidden="true" />
            {filtersActive && <span className={styles.filtersDot} aria-hidden="true" />}
          </button>
        </div>
        <ApproximateNotice variant="inline" />
        <div className={styles.viewSwitch} role="group" aria-label="Widok">
          <button type="button" aria-pressed={view === 'map'} onClick={() => setView('map')}>
            Mapa
          </button>
          <button type="button" aria-pressed={view === 'list'} onClick={() => setView('list')}>
            Lista
          </button>
        </div>
      </div>

      <aside className={styles.panel} aria-label="Wyniki wyszukiwania">
        <div className={styles.intro}>
          <h1 className={styles.title}>Kampanie w okolicy</h1>
          <p className={styles.lead}>Kup razem z sąsiadami, odbierz osobiście. Im więcej osób, tym niższa cena.</p>
        </div>

        {guest && <HowItWorks />}

        <div className={styles.panelFilters}>{filters(false)}</div>

        {!place ? (
          <Notice
            title="Skąd szukamy?"
            actions={
              <button type="button" className={buttonClass('primary')} onClick={openDialog}>
                Wybierz lokalizację
              </button>
            }
          >
            <p>Wybierz miejsce, a pokażemy kampanie z punktem odbioru w wybranym promieniu.</p>
          </Notice>
        ) : (
          <>
            <div className={styles.resultsHeader}>
              <p className={styles.count} aria-live="polite">
                {query.isPending ? 'Szukam kampanii…' : `${countText} w promieniu ${formatRadius(queryRadius)}`}
              </p>
              <div className={styles.sort}>
                <SortSelect sort={sort} onSort={onSort} />
              </div>
            </div>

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
              <ul className={styles.list} aria-hidden="true">
                {[0, 1, 2].map((i) => (
                  <li key={i} className={styles.skeleton} />
                ))}
              </ul>
            ) : campaigns.length === 0 ? (
              <Notice
                illustration={<Illustration kind="nearby" />}
                title={
                  filtersActive
                    ? `Nic nie pasuje w promieniu ${formatRadius(queryRadius)}`
                    : `W promieniu ${formatRadius(queryRadius)} nikt jeszcze nie zbiera`
                }
                actions={
                  <>
                    {radiusKm < RADIUS_MAX && (
                      <button
                        type="button"
                        className={buttonClass('primary')}
                        onClick={() => setRadius(radiusKm < 20 ? 20 : RADIUS_MAX)}
                      >
                        Zwiększ do {formatRadius(radiusKm < 20 ? 20 : RADIUS_MAX)}
                      </button>
                    )}
                    {filtersActive ? (
                      <button type="button" className={buttonClass('link')} onClick={clearFilters}>
                        Wyczyść filtry
                      </button>
                    ) : (
                      <Link to="/create" className={buttonClass('secondary')}>
                        Utwórz kampanię
                      </Link>
                    )}
                  </>
                }
              >
                <p>
                  {filtersActive
                    ? 'Zmień frazę albo kategorię, albo zwiększ promień.'
                    : 'Zwiększ promień albo załóż pierwszą kampanię w okolicy.'}
                </p>
              </Notice>
            ) : (
              <>
                <ul className={styles.list} aria-busy={query.isFetching}>
                  {campaigns.map((c) => (
                    <li key={c.id}>
                      <CampaignCard
                        ref={(el) => {
                          if (el) cardRefs.current.set(c.id, el);
                          else cardRefs.current.delete(c.id);
                        }}
                        campaign={c}
                        selected={c.id === selectedId}
                        // Beside the map a card shows its pin; on a phone the list is on its own, so a
                        // card opens the campaign.
                        onSelect={isPhone ? undefined : (id) => setSelection(id === selectedId ? null : { id, from: 'list' })}
                        onHover={setHoveredId}
                        now={now}
                      />
                    </li>
                  ))}
                </ul>
                {query.hasNextPage && (
                  <button
                    type="button"
                    className={buttonClass('secondary', { block: true })}
                    onClick={() => void query.fetchNextPage()}
                    disabled={query.isFetchingNextPage}
                  >
                    {query.isFetchingNextPage ? 'Wczytuję…' : `Pokaż więcej (${campaigns.length} z ${total})`}
                  </button>
                )}
              </>
            )}
          </>
        )}
      </aside>

      <section className={styles.mapArea} aria-label="Mapa">
        <div className={styles.mapBox}>
          <NearbyMap
            place={place}
            radiusKm={radiusKm}
            campaigns={campaigns}
            selectedId={selectedId}
            hoveredId={hoveredId}
            onSelect={(id) => setSelection(id ? { id, from: 'map' } : null)}
            picking={picking}
            onPick={(lat, lng) => choosePoint(lat, lng, 'map')}
            onCancelPick={() => setPicking(false)}
            showPopup={!isPhone}
            visible={!isPhone || view === 'map'}
            selectedFromList={selection?.from === 'list'}
          />
        </div>

        {/* Phone: the selected (or nearest) campaign under the map. */}
        {place && (
          <div className={styles.phoneSheet}>
            <div className={styles.phoneSheetHeader}>
              <p className={styles.phoneSheetCount}>
                {query.isPending ? 'Szukam kampanii…' : `${countText} w pobliżu`}
              </p>
              {campaigns.length > 0 && (
                <button type="button" className={styles.phoneSheetLink} onClick={() => setView('list')}>
                  Pokaż listę
                </button>
              )}
            </div>
            {(selected ?? campaigns[0]) && <CompactCampaignCard campaign={(selected ?? campaigns[0])!} now={now} />}
          </div>
        )}
      </section>

      {isPhone && (
        <Sheet open={filtersOpen} onClose={() => setFiltersOpen(false)} title="Filtry">
          {filters(true)}
          <div className={styles.sheetActions}>
            {filtersActive && (
              <button type="button" className={buttonClass('link')} onClick={clearFilters}>
                Wyczyść filtry
              </button>
            )}
            <button type="button" className={buttonClass('primary')} onClick={() => setFiltersOpen(false)}>
              Pokaż {countText}
            </button>
          </div>
        </Sheet>
      )}
    </div>
  );
}
