import { Map as MapIcon, TriangleAlert, X } from 'lucide-react';
import { useLocation, useNavigate } from 'react-router';

import styles from './ApproximateNotice.module.css';
import { formatAccuracy } from './geolocation';
import { useLocationChoice } from './LocationContext';

interface Props {
  /** Under the header pill it floats over the page; in the phone bar it takes its own row. */
  variant: 'floating' | 'inline';
}

/** Shown under the location pill when the browser location is only approximate. */
export function ApproximateNotice({ variant }: Props) {
  const { approximateM, dismissApproximate, setPicking } = useLocationChoice();
  const navigate = useNavigate();
  const { pathname } = useLocation();

  if (approximateM === null) {
    return null;
  }

  const pointOnMap = () => {
    setPicking(true);
    if (pathname !== '/campaigns') {
      navigate('/campaigns');
    }
  };

  return (
    <div className={`${styles.notice} ${variant === 'floating' ? styles.floating : ''}`} role="status">
      <TriangleAlert size={18} aria-hidden="true" className={styles.icon} />
      <p className={styles.text}>
        Lokalizacja przybliżona ({formatAccuracy(approximateM)}). Sprawdź na mapie albo wskaż punkt ręcznie.
      </p>
      <button type="button" className={styles.close} onClick={dismissApproximate} aria-label="Zamknij komunikat">
        <X size={18} aria-hidden="true" />
      </button>
      <button type="button" className={styles.action} onClick={pointOnMap}>
        <MapIcon size={18} aria-hidden="true" />
        Wskaż na mapie
      </button>
    </div>
  );
}
