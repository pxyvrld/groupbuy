import { Clock, Crosshair, LoaderCircle, LockKeyhole, Map as MapIcon } from 'lucide-react';
import { useState } from 'react';
import { useLocation, useNavigate } from 'react-router';

import { RadiusControl } from '../features/nearby/RadiusControl';
import { formatRadius } from '../lib/format';
import { Sheet } from '../ui/Sheet';
import { currentPosition, GeolocationError, geolocationMessage } from './geolocation';
import { useLocationChoice } from './LocationContext';
import styles from './LocationDialog.module.css';

/**
 * "Skąd szukamy?" (mockup mobile-location): use the browser location, point on the map,
 * recent choices and the radius. A bottom sheet on the phone, a centred dialog on wider screens.
 */
export function LocationDialog() {
  const { place, radiusKm, recent, setRadius, choosePoint, chooseRecent, setPicking, dialogOpen, closeDialog } =
    useLocationChoice();
  const [locating, setLocating] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const navigate = useNavigate();
  const { pathname } = useLocation();

  const goToSearch = () => {
    if (pathname !== '/campaigns') {
      navigate('/campaigns');
    }
  };

  const close = () => {
    setError(null);
    closeDialog();
  };

  const locateMe = async () => {
    setError(null);
    setLocating(true);
    try {
      const { lat, lng } = await currentPosition();
      choosePoint(lat, lng, 'gps');
      close();
      goToSearch();
    } catch (e) {
      setError(e instanceof GeolocationError ? e.message : geolocationMessage(null));
    } finally {
      setLocating(false);
    }
  };

  const pointOnMap = () => {
    setPicking(true);
    close();
    goToSearch();
  };

  return (
    <Sheet open={dialogOpen} onClose={close} title="Skąd szukamy?">
      <p className={styles.lead}>Pokażemy kampanie z punktem odbioru w wybranym promieniu od tego miejsca.</p>

      <button type="button" className={styles.primary} onClick={locateMe} disabled={locating}>
        {locating ? (
          <LoaderCircle size={22} className={styles.spin} aria-hidden="true" />
        ) : (
          <Crosshair size={22} aria-hidden="true" />
        )}
        {locating ? 'Ustalam lokalizację…' : 'Użyj mojej lokalizacji'}
      </button>
      {error && (
        <p className={styles.error} role="alert">
          {error}
        </p>
      )}

      <button type="button" className={styles.secondary} onClick={pointOnMap}>
        <MapIcon size={24} aria-hidden="true" className={styles.secondaryIcon} />
        <span className={styles.secondaryLabel}>Wskaż punkt na mapie</span>
        <span className={styles.secondaryHint}>gdy nie chcesz udostępniać</span>
      </button>

      {recent.length > 0 && (
        <section className={styles.section} aria-labelledby="recent-title">
          <h3 id="recent-title" className={styles.sectionTitle}>
            Ostatnio wybrane
          </h3>
          <ul className={styles.recent}>
            {recent.map((r) => {
              const current = place !== null && r.lat === place.lat && r.lng === place.lng;
              return (
                <li key={`${r.lat},${r.lng}`}>
                  <button
                    type="button"
                    className={styles.recentItem}
                    aria-current={current ? 'true' : undefined}
                    onClick={() => {
                      chooseRecent(r);
                      close();
                      goToSearch();
                    }}
                  >
                    <Clock size={22} aria-hidden="true" className={styles.recentIcon} />
                    <span className={styles.recentText}>
                      <span className={styles.recentLabel}>{r.label}</span>
                      <span className={styles.recentRadius}>promień {formatRadius(r.radiusKm)}</span>
                    </span>
                  </button>
                </li>
              );
            })}
          </ul>
        </section>
      )}

      <section className={styles.section}>
        <RadiusControl value={radiusKm} onChange={setRadius} layout="sheet" />
      </section>

      <p className={styles.privacy}>
        <LockKeyhole size={20} aria-hidden="true" className={styles.privacyIcon} />
        <span>
          Lokalizację zapamiętujemy tylko w tej przeglądarce. Nie wysyłamy jej do Twojego konta. Nazwę okolicy
          podpowiada OpenStreetMap na podstawie punktu przybliżonego do ok. 1 km.
        </span>
      </p>
    </Sheet>
  );
}
