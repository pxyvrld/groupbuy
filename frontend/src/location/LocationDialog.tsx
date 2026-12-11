import { Clock, Crosshair, LoaderCircle, LockKeyhole, Map as MapIcon } from 'lucide-react';
import { useState } from 'react';
import { useLocation, useNavigate } from 'react-router';

import { RadiusControl } from '../features/nearby/RadiusControl';
import { formatRadius } from '../lib/format';
import { Sheet } from '../ui/Sheet';
import { currentPosition, GeolocationError, geolocationMessage } from './geolocation';
import { useLocationChoice } from './LocationContext';
import styles from './LocationDialog.module.css';

/** Recent choices shown in the dialog; more are stored, but three keep it on one screen. */
const RECENT_SHOWN = 3;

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
      const { lat, lng, accuracyM } = await currentPosition();
      choosePoint(lat, lng, 'gps', accuracyM);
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

  const privacy = (
    <p className={styles.privacy}>
      <LockKeyhole size={16} aria-hidden="true" className={styles.privacyIcon} />
      <span>
        Lokalizacja zostaje w tej przeglądarce. Nazwę okolicy podaje OpenStreetMap na podstawie punktu
        zaokrąglonego do ok. 1 km.
      </span>
    </p>
  );

  return (
    <Sheet open={dialogOpen} onClose={close} title="Skąd szukamy?" footer={privacy}>
      <p className={styles.lead}>Pokażemy kampanie z punktem odbioru w wybranym promieniu od tego miejsca.</p>

      <div className={styles.choices}>
        <button type="button" className={styles.primary} onClick={locateMe} disabled={locating}>
          {locating ? (
            <LoaderCircle size={18} className={styles.spin} aria-hidden="true" />
          ) : (
            <Crosshair size={18} aria-hidden="true" />
          )}
          {locating ? 'Ustalam lokalizację…' : 'Użyj mojej lokalizacji'}
        </button>
        {error && (
          <p className={styles.error} role="alert">
            {error}
          </p>
        )}

        <button type="button" className={styles.secondary} onClick={pointOnMap}>
          <MapIcon size={18} aria-hidden="true" className={styles.secondaryIcon} />
          <span className={styles.secondaryText}>
            <span className={styles.secondaryLabel}>Wskaż punkt na mapie</span>
            <span className={styles.secondaryHint}>gdy nie chcesz udostępniać</span>
          </span>
        </button>
      </div>

      {recent.length > 0 && (
        <section className={styles.section} aria-labelledby="recent-title">
          <h3 id="recent-title" className={styles.sectionTitle}>
            Ostatnio wybrane
          </h3>
          <ul className={styles.recent}>
            {recent.slice(0, RECENT_SHOWN).map((r) => {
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
                    <Clock size={16} aria-hidden="true" className={styles.recentIcon} />
                    <span className={styles.recentLabel}>{r.label}</span>
                    <span className={styles.recentRadius}>{formatRadius(r.radiusKm)}</span>
                  </button>
                </li>
              );
            })}
          </ul>
        </section>
      )}

      <RadiusControl value={radiusKm} onChange={setRadius} layout="sheet" />
    </Sheet>
  );
}
